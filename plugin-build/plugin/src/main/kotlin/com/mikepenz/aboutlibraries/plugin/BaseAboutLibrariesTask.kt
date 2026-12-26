package com.mikepenz.aboutlibraries.plugin

import com.mikepenz.aboutlibraries.plugin.AboutLibrariesExtension.Companion.PROP_EXPORT_VARIANT
import com.mikepenz.aboutlibraries.plugin.AboutLibrariesExtension.Companion.PROP_PREFIX
import com.mikepenz.aboutlibraries.plugin.util.DependencyCollector
import com.mikepenz.aboutlibraries.plugin.util.DependencyCoordinates
import com.mikepenz.aboutlibraries.plugin.util.DependencyData
import com.mikepenz.aboutlibraries.plugin.util.LibraryPostProcessor
import org.apache.maven.model.io.xpp3.MavenXpp3Reader
import org.gradle.api.DefaultTask
import org.gradle.api.artifacts.Configuration
import org.gradle.api.artifacts.ConfigurationContainer
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.dsl.DependencyHandler
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.plugins.ExtensionContainer
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.work.DisableCachingByDefault
import org.jetbrains.kotlin.gradle.dsl.KotlinSingleTargetExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinTargetsContainer
import org.slf4j.LoggerFactory
import java.io.File
import java.util.regex.Pattern

@DisableCachingByDefault(because = "Abstract base task; concrete subclasses opt in via @CacheableTask")
abstract class BaseAboutLibrariesTask : DefaultTask() {

    /**
     * Getter-only accessor for the project extension. Implemented as a `get()` (not a backing
     * field) so the extension instance is not serialized into the configuration cache. Each
     * call resolves it fresh from `project.extensions`, which is only safe during the
     * configuration phase — every consumer below is field-initializer or [configure] scoped.
     */
    @get:Internal
    protected val extension: AboutLibrariesExtension
        get() = project.extensions.getByType(AboutLibrariesExtension::class.java)

    @Input
    val collectAll = extension.collect.all

    @Input
    val includeTestVariants = extension.collect.includeTestVariants

    @Input
    val includePlatform = extension.collect.includePlatform

    @Input
    val filterVariants = extension.collect.filterVariants

    @Input
    val includeTargets = extension.collect.includeTargets

    @get:Optional
    @get:Input
    abstract val variant: Property<String>

    @Input
    val requireLicense = extension.library.requireLicense

    /**
     * Derived `Provider<Set<String>>` over [AboutLibrariesExtension.library]
     * [LibraryConfig.exclusionPatterns]. The extension property is typed `SetProperty<Pattern>`
     * to preserve source compatibility with pre-CC builds; `java.util.regex.Pattern` is not
     * configuration-cache serialisable, so the task consumes a string-mapped view. Gradle
     * finalises the provider at CC store time, so only the realised `Set<String>` — not the
     * upstream `Pattern` values — is written to the configuration cache.
     *
     * Flags set on the original [Pattern] (e.g. [Pattern.CASE_INSENSITIVE], [Pattern.MULTILINE],
     * [Pattern.LITERAL]) are encoded into the serialised string via inline flag prefixes
     * (`(?imsx...)`) and [Pattern.quote] so downstream recompilation with `String.toRegex()`
     * preserves matching semantics — see [toSerializedRegex].
     */
    @get:Input
    val exclusionPatterns: Provider<Set<String>> = extension.library.exclusionPatterns.map { patterns ->
        patterns.mapTo(LinkedHashSet(patterns.size), ::toSerializedRegex)
    }

    @Input
    val duplicationMode = extension.library.duplicationMode

    @Input
    val duplicationRule = extension.library.duplicationRule

    @Input
    val mergePlatformArtifacts = extension.library.mergePlatformArtifacts

    @Input
    val mapLicensesToSpdx = extension.license.mapLicensesToSpdx

    @Input
    val allowedLicenses = extension.license.allowedLicenses

    @Input
    val allowedLicensesMap = extension.license.allowedLicensesMap

    @Input
    open val offlineMode: Property<Boolean> = extension.offlineMode

    @Input
    open val fetchRemoteLicense: Provider<Boolean> = extension.collect.fetchRemoteLicense.map { it && !offlineMode.get() }

    @Input
    open val fetchRemoteFunding: Provider<Boolean> = extension.collect.fetchRemoteFunding.map { it && !offlineMode.get() }

    @Input
    val additionalLicenses = extension.license.additionalLicenses

    @Input
    val includeLicenses = extension.license.includeLicenses

    @Input
    val preferredLicenses = extension.license.preferredLicenses

    @Input
    val preferredLicensesPerLibrary = extension.license.preferredLicensesPerLibrary

    @Input
    @Optional
    val gitHubApiToken = extension.collect.gitHubApiToken

    @get:Input
    abstract val excludeFields: SetProperty<String>

    @get:Input
    abstract val includeMetaData: Property<Boolean>

    @get:Input
    abstract val prettyPrint: Property<Boolean>

    @Optional
    @PathSensitive(value = PathSensitivity.RELATIVE)
    @InputDirectory
    val configPath: DirectoryProperty = extension.collect.configPath

    /**
     * Names of the Gradle configurations selected during [configure].
     */
    @get:Internal
    internal abstract val configurationNames: ListProperty<String>

    /**
     * Maps configuration name → list of [DependencyCoordinates] for all external module
     * dependencies in that configuration.
     *
     * Stored as a typed `MapProperty<String, List<DependencyCoordinates>>` (rather than a
     * pipe-encoded `MapProperty<String, String>`) so the value is consumed without any
     * string parsing at execution time. [DependencyCoordinates] is `java.io.Serializable`,
     * which is all the configuration cache requires.
     *
     * Marked `@Input` so the task build-cache key reflects which dependency versions are
     * present — a version change produces a different value and triggers a cache miss.
     */
    @get:Input
    internal abstract val configToCoordinates: MapProperty<String, List<DependencyCoordinates>>

    /**
     * Maps configuration name → the Kotlin target name that consumes it (`jvm`, `android`,
     * `iosX64`, …), for the configurations selected during [configure].
     *
     * Derived from the Kotlin target model ([KotlinTarget.getCompilations]) rather than from the
     * `org.jetbrains.kotlin.platform.type` attribute: that attribute is absent on source-set level
     * configurations (`jvmMainCompileClasspath`) and cannot tell `wasmJs` from `wasmWasi`.
     *
     * Empty for projects without the Kotlin plugin; [LibraryPostProcessor] applies the
     * configuration-name fallback for anything missing here.
     */
    @get:Input
    internal abstract val configToTarget: MapProperty<String, String>

    /**
     * Maps "group:artifact:version" → absolute path of the resolved POM file for every external
     * module dependency (including transitively discovered parent POMs).
     *
     * Populated eagerly during [configure] via detached configurations + parent POM walking.
     * Eager evaluation guarantees no `Configuration` instances are captured into provider
     * closures and serialized into the configuration cache.
     *
     * Approach mirrors google/play-services-plugins#365 (`oss-licenses-plugin`), which
     * pre-resolves artifact-to-file mappings at configuration time and exposes them as a lazy
     * task property.
     *
     * Marked `@Internal` because the actual file content is tracked via [pomFiles]; this map
     * only stores the coordinate→path lookup for execution-time use.
     */
    @get:Internal
    internal abstract val pomFileMap: MapProperty<String, String>

    /**
     * Resolved POM files for all external module dependencies.
     *
     * This is the proper Gradle input declaration for content-addressed UP-TO-DATE tracking:
     * if any POM file's content changes (or new POMs are added/removed) the task will be
     * re-executed. Path-sensitivity is `NONE` so cache keys are portable across machines.
     */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val pomFiles: ConfigurableFileCollection

    open fun configure() {
        excludeFields.set(project.provider {
            val config = extension.exports.findByName(variant.getOrElse(""))
            config?.excludeFields?.orNull?.takeIf { it.isNotEmpty() } ?: extension.export.excludeFields.get()
        })

        if (!includeMetaData.isPresent) {
            includeMetaData.set(project.provider {
                val config = extension.exports.findByName(variant.getOrElse(""))
                config?.includeMetaData?.orNull ?: extension.export.includeMetaData.get()
            })
        }

        if (!prettyPrint.isPresent) {
            prettyPrint.set(project.provider {
                val config = extension.exports.findByName(variant.getOrElse(""))
                config?.prettyPrint?.orNull ?: extension.export.prettyPrint.get()
            })
        }

        if (!variant.isPresent) {
            variant.set(
                project.providers.gradleProperty("${PROP_PREFIX}${PROP_EXPORT_VARIANT}").orElse(
                    project.providers.gradleProperty(PROP_EXPORT_VARIANT).orElse(
                        extension.export.variant
                    )
                )
            )
        }

        val filter = filterVariants.get() + (variant.orNull?.let { arrayOf(it) } ?: emptyArray())

        val selectedConfigs = project.configurations.filterNot { config ->
            config.shouldSkip(includeTestVariants.get())
        }.filter { config ->
            val cn = config.name
            if (collectAll.get()) {
                // collect configurations for the variants we are interested in
                if (filter.isEmpty() || filter.any { cn.contains(it) }) {
                    LOGGER.info("Collecting dependencies from config: $cn")
                    true
                } else {
                    LOGGER.info("Skipping config: $cn")
                    false
                }
            } else {
                if (cn.endsWith("CompileClasspath", true)) {
                    val variant = cn.removeSuffix("CompileClasspath")
                    if (filter.isEmpty() || filter.contains(variant)) {
                        LOGGER.info("Collecting dependencies for compile time variant $variant from config: $cn")
                        true
                    } else {
                        LOGGER.info("Skipping compile time variant $variant from config: $cn")
                        false
                    }
                } else if (cn.endsWith("RuntimeClasspath", true)) {
                    val variant = cn.removeSuffix("RuntimeClasspath")
                    if (filter.isEmpty() || filter.contains(variant)) {
                        LOGGER.info("Collecting dependencies for runtime variant $variant from config: $cn")
                        true
                    } else {
                        LOGGER.info("Skipping runtime variant $variant from config: $cn")
                        false
                    }
                } else {
                    LOGGER.debug("Skipping configuration $cn")
                    false
                }
            }
        }

        configurationNames.set(selectedConfigs.map { it.name })

        // Deferred: the Kotlin plugin may still be applied after this task is configured. Gradle
        // finalizes the provider at configuration-cache store time, by which point it is present.
        // Captures the extension container rather than the `Project` itself, matching the
        // handling of `dependencyHandler`/`configContainer` below.
        val selectedConfigNames = selectedConfigs.mapTo(HashSet()) { it.name }
        val extensionContainer = project.extensions
        configToTarget.set(project.provider {
            collectKotlinTargets(extensionContainer).filterKeys { it in selectedConfigNames }
        })

        val capturedIncludePlatform = includePlatform.get()
        val capturedMergePlatformArtifacts = mergePlatformArtifacts.get()
        val capturedConfigs = selectedConfigs
        val dependencyHandler = project.dependencies
        val configContainer = project.configurations

        val resolvedProvider = project.provider {
            val collector = DependencyCollector(capturedIncludePlatform, capturedMergePlatformArtifacts)
            val perConfigCoords = LinkedHashMap<String, List<DependencyCoordinates>>(capturedConfigs.size)
            val unionCoords = LinkedHashSet<DependencyCoordinates>()
            for (config in capturedConfigs) {
                val root = config.incoming.resolutionResult.rootComponent.get()
                // Sort per-config coordinates by cacheKey() so the @Input map value is stable across
                // runs and machines. The dependency-graph walk visits children in
                // `ResolvedComponentResult.getDependencies()` iteration order, which is not formally
                // specified — sorting is what guarantees a portable build-cache key.
                val coords = collector.loadDependencyCoordinates(root).sortedBy { it.cacheKey() }
                perConfigCoords[config.name] = coords
                unionCoords.addAll(coords)
            }
            val resolvedPomMap = if (unionCoords.isEmpty()) emptyMap<String, String>()
            else resolvePomFiles(unionCoords, dependencyHandler, configContainer)
            perConfigCoords to resolvedPomMap
        }

        configToCoordinates.set(resolvedProvider.map { it.first })
        pomFileMap.set(resolvedProvider.map { it.second })

        // Register the actual POM files as @InputFiles for content-addressed UP-TO-DATE tracking.
        pomFiles.from(resolvedProvider.map { it.second.values.map { path -> File(path) } })
        pomFiles.finalizeValueOnRead()
    }

    /**
     * Resolves POM files for every coordinate in [initialCoordinates], including parent POMs
     * reachable via the `<parent>` element.
     *
     * Detached configurations are batched in **version slots** to keep their count bounded by
     * the maximum number of conflicting versions per `group:artifact`, rather than the total
     * coordinate count. Slot 0 contains the first version of each `g:a`, slot 1 the second,
     * and so on. Within a slot every coordinate is unique by `g:a`, so Gradle's conflict
     * resolver cannot silently discard versions.
     *
     * Phase 1 fetches the initial union of coordinates collected from every configuration.
     * Phase 2 repeatedly drains the parent-POM queue and fetches each level in slot batches
     * until no new parents are discovered.
     */
    private fun resolvePomFiles(
        initialCoordinates: Set<DependencyCoordinates>,
        dependencyHandler: DependencyHandler,
        configContainer: ConfigurationContainer,
    ): Map<String, String> {
        val pomMap = LinkedHashMap<String, String>(initialCoordinates.size * 2)
        val parentsToFetch = ArrayDeque<DependencyCoordinates>()
        val attempted = HashSet<String>(initialCoordinates.size * 2)

        // Phase 1: initial coordinates.
        fetchInVersionSlots(initialCoordinates, pomMap, parentsToFetch, attempted, dependencyHandler, configContainer)

        // Phase 2: parent POMs, drained one level at a time so parents-of-parents land in
        // the next iteration. Each level is itself batched into version slots. Drain into a
        // `LinkedHashSet` so sibling artifacts that share the same parent (e.g. several modules
        // of one project pointing at the same parent POM) collapse to a single fetch instead of
        // landing in separate slots.
        while (parentsToFetch.isNotEmpty()) {
            val level = LinkedHashSet<DependencyCoordinates>(parentsToFetch.size)
            while (parentsToFetch.isNotEmpty()) level.add(parentsToFetch.removeFirst())
            fetchInVersionSlots(level, pomMap, parentsToFetch, attempted, dependencyHandler, configContainer)
        }

        return pomMap
    }

    /**
     * Partitions [coordinates] by `group:artifact` and fetches them in version slots: each
     * slot becomes a single detached configuration containing at most one version per
     * `group:artifact`, so Gradle's conflict resolver leaves every requested version intact.
     */
    private fun fetchInVersionSlots(
        coordinates: Collection<DependencyCoordinates>,
        pomMap: MutableMap<String, String>,
        parentsToFetch: ArrayDeque<DependencyCoordinates>,
        attempted: MutableSet<String>,
        dependencyHandler: DependencyHandler,
        configContainer: ConfigurationContainer,
    ) {
        if (coordinates.isEmpty()) return
        val byGa = LinkedHashMap<String, ArrayList<DependencyCoordinates>>()
        for (coord in coordinates) {
            if (coord.cacheKey() in attempted) continue
            byGa.getOrPut("${coord.group}:${coord.artifact}") { ArrayList(1) }.add(coord)
        }
        if (byGa.isEmpty()) return
        val maxSlots = byGa.values.maxOf { it.size }
        for (slot in 0 until maxSlots) {
            val batch = ArrayList<DependencyCoordinates>(byGa.size)
            for (versions in byGa.values) {
                if (slot < versions.size) batch.add(versions[slot])
            }
            if (batch.isNotEmpty()) fetchPomBatch(batch, pomMap, parentsToFetch, attempted, dependencyHandler, configContainer)
        }
    }

    /**
     * Resolves the [batch] of POM coordinates into a single detached configuration, populating
     * [pomMap] with `<group:artifact:version> → absolute path` entries and queueing any newly
     * discovered parent coordinates onto [parentsToFetch].
     *
     * The caller guarantees [batch] contains at most one version per `group:artifact`.
     */
    private fun fetchPomBatch(
        batch: List<DependencyCoordinates>,
        pomMap: MutableMap<String, String>,
        parentsToFetch: ArrayDeque<DependencyCoordinates>,
        attempted: MutableSet<String>,
        dependencyHandler: DependencyHandler,
        configContainer: ConfigurationContainer,
    ) {
        if (batch.isEmpty()) return
        // Mark every coordinate in this batch as attempted so we don't requeue them on failure.
        batch.forEach { attempted.add(it.cacheKey()) }

        val pomDeps = batch.map { dependencyHandler.create("${it.group}:${it.artifact}:${it.version}@pom") }.toTypedArray()
        val detached = configContainer.detachedConfiguration(*pomDeps).apply {
            isCanBeConsumed = false
            isCanBeResolved = true
            // `@pom` deps don't pull transitives, but disabling explicitly skips graph-build.
            isTransitive = false
        }

        try {
            val artifacts = detached.incoming.artifactView { view -> view.lenient(true) }.artifacts
            for (artifact in artifacts) {
                val id = artifact.id.componentIdentifier as? ModuleComponentIdentifier ?: continue
                val key = "${id.group}:${id.module}:${id.version}"
                if (pomMap.containsKey(key)) continue
                val file = artifact.file
                pomMap[key] = file.absolutePath

                // Parse the POM to discover the parent and queue it for the next level.
                val parent = readParent(file) ?: continue
                val parentCoords = DependencyCoordinates(parent.first, parent.second, parent.third)
                if (parentCoords.cacheKey() !in attempted) {
                    parentsToFetch.add(parentCoords)
                }
            }
        } catch (e: Exception) {
            LOGGER.warn("Failed to resolve POM batch (${batch.joinToString { it.cacheKey() }}); some library metadata may be incomplete", e)
        }
    }

    /** Returns the parent (groupId, artifactId, version) of [pomFile], or null if absent. */
    private fun readParent(pomFile: File): Triple<String, String, String>? {
        return try {
            val model = pomFile.inputStream().use { MavenXpp3Reader().read(it) }
            val p = model.parent ?: return null
            if (p.groupId.isNullOrEmpty() || p.artifactId.isNullOrEmpty() || p.version.isNullOrEmpty()) null
            else Triple(p.groupId, p.artifactId, p.version)
        } catch (e: Exception) {
            LOGGER.debug("Failed to parse POM ${pomFile.name}: ${e.message}")
            null
        }
    }

    /**
     * Builds a [LibraryPostProcessor] using only serialized task properties — no [project] access.
     *
     * Both [configToCoordinates] and [pomFileMap] are task properties whose values were
     * computed at configuration time. At execution time we simply read them, making the method
     * fully compatible with Gradle's configuration cache and project-isolation requirements.
     */
    internal fun createLibraryPostProcessor(): LibraryPostProcessor {
        val configDirectory = configPath.orNull
        val realPath = if (configDirectory != null) {
            val file = configDirectory.asFile
            if (file.exists()) file else {
                LOGGER.warn("Couldn't find provided path in: '${file.absolutePath}'")
                null
            }
        } else null

        if (LOGGER.isDebugEnabled) LOGGER.debug("==> ABOUTLIBRARIES: Resolving dependency data at execution time")

        val resolvedPerConfigCoords: Map<String, List<DependencyCoordinates>> = configToCoordinates.get()
        val resolvedPomFileMap: Map<String, File> = pomFileMap.get().mapValues { (_, path) -> File(path) }

        // Parse each unique coordinate exactly once across all configurations. Without this,
        // overlapping classpaths (e.g. compile + runtime sharing the same deps) would re-run
        // the Maven Model Builder for each occurrence — a measurable execution-time cost on
        // larger projects.
        val allCoords: Set<DependencyCoordinates> = resolvedPerConfigCoords.values.flatten().toSet()
        val parsedByCoord: Map<DependencyCoordinates, DependencyData> = DependencyCollector(includePlatform.get(), mergePlatformArtifacts.get())
            .loadDependenciesFromCoordinates(allCoords, resolvedPomFileMap)
            .associateBy { it.dependencyCoordinates }
        val variantToDependencyData = resolvedPerConfigCoords.mapValues { (_, coords) ->
            coords.mapNotNull { parsedByCoord[it] }
        }

        if (LOGGER.isDebugEnabled) LOGGER.debug("==> ABOUTLIBRARIES: Dependency resolution complete")

        return LibraryPostProcessor(
            variantToDependencyData = variantToDependencyData,
            configFolder = realPath,
            exclusionPatterns = exclusionPatterns.get(),
            includeLicenses = includeLicenses.get(),
            preferredLicenses = preferredLicenses.get(),
            preferredLicensesPerLibrary = preferredLicensesPerLibrary.get(),
            offlineMode = offlineMode.get(),
            fetchRemoteLicense = fetchRemoteLicense.get(),
            fetchRemoteFunding = fetchRemoteFunding.get(),
            additionalLicenses = additionalLicenses.get(),
            duplicationMode = duplicationMode.get(),
            duplicationRule = duplicationRule.get(),
            variant = variant.orNull,
            mapLicensesToSpdx = mapLicensesToSpdx.get(),
            gitHubToken = gitHubApiToken.orNull,
            includeTargets = includeTargets.get(),
            configToTarget = configToTarget.get(),
        )
    }

    /** Skip test and non-resolvable configurations */
    private fun Configuration.shouldSkip(includeTestVariants: Boolean) = !isCanBeResolved || (!includeTestVariants && isTest)

    /**
     * Determines whether a configuration is a test configuration.
     *
     * Combines three independent checks so all real-world Gradle/AGP/KMP test classpath naming
     * conventions are caught:
     *
     *  1. `name.startsWith("test", ignoreCase)` — plain JVM (`testCompileClasspath`,
     *     `testRuntimeClasspath`) and any variant beginning with "test".
     *  2. `name.contains("Test")` (case-sensitive) — camelCase test configs that don't start
     *     with "test", including KMP source sets (`jvmTestCompileClasspath`,
     *     `desktopTestRuntimeClasspath`, `iosTestCompileClasspath`, …) and Android variants
     *     (`debugAndroidTestCompileClasspath`, `releaseUnitTestRuntimeClasspath`,
     *     `androidUnitTestRuntimeClasspath`, …). Case-sensitive matching avoids false positives
     *     on unrelated names like `attestation` or `latest`.
     *  3. Hierarchy traversal — safety net for non-standard configs that extend `testCompile`
     *     or `androidTestCompile` without having "test" in their own name. This forces some
     *     configuration realisation, but it is necessary for correctness on edge cases.
     *
     * Based on the gist by @eygraber https://gist.github.com/eygraber/482e9942d5812e9efa5ace016aac4197
     * Via https://github.com/google/play-services-plugins/blob/master/oss-licenses-plugin/src/main/groovy/com/google/android/gms/oss/licenses/plugin/LicensesTask.groovy
     */
    private val Configuration.isTest
        get() = name.startsWith("test", ignoreCase = true) ||
            name.contains("Test") ||
            hierarchy.any { parent ->
                parent.name.contains("testCompile", ignoreCase = true) ||
                    parent.name.contains("androidTestCompile", ignoreCase = true)
            }

    companion object {
        private val LOGGER = LoggerFactory.getLogger(BaseAboutLibrariesTask::class.java)!!
    }
}

/**
 * Builds a `configurationName` → Kotlin target name map from the project's Kotlin target model.
 *
 * A configuration is attributed to the target whose compilation declares it as its compile or
 * runtime dependency configuration, which is exact (it separates `wasmJs` from `wasmWasi`, and
 * `iosX64` from `iosArm64`) where the `org.jetbrains.kotlin.platform.type` attribute is not.
 *
 * Returns an empty map when the Kotlin plugin is not applied. The `kotlin` extension is looked up
 * by name so no Kotlin Gradle Plugin class is touched in that case — the plugin declares KGP as
 * `compileOnly`.
 *
 * Targets with a blank name are skipped: the single-target extensions (`kotlin("android")`,
 * `kotlin("jvm")`) name their only target `""`, because there is no sibling to disambiguate it
 * from. Such a project compiles for exactly one target, so there is nothing to attribute and
 * nothing a consumer could filter by.
 */
private fun collectKotlinTargets(extensions: ExtensionContainer): Map<String, String> {
    val kotlin = extensions.findByName("kotlin") ?: return emptyMap()
    val targets = when (kotlin) {
        is KotlinTargetsContainer -> kotlin.targets
        is KotlinSingleTargetExtension<*> -> listOf(kotlin.target)
        else -> return emptyMap()
    }
    return buildMap {
        targets.forEach { target ->
            val name = target.targetName.takeIf { it.isNotBlank() } ?: return@forEach
            target.compilations.forEach { compilation ->
                put(compilation.compileDependencyConfigurationName, name)
                compilation.runtimeDependencyConfigurationName?.let { put(it, name) }
            }
        }
    }
}

/**
 * Serialise a [Pattern] into a configuration-cache-safe regex string that, when recompiled via
 * `String.toRegex()` (or `Pattern.compile(String)`), matches identically to the original.
 *
 * Flags are encoded as an inline flag prefix `(?imsx...)` supported by `java.util.regex`.
 * [Pattern.LITERAL] is expanded by wrapping the body in [Pattern.quote] (Java's regex engine has
 * no inline equivalent). [Pattern.CANON_EQ] has no inline form in `java.util.regex`, so a
 * `Pattern` using canonical equivalence matching cannot round-trip through a string and is
 * rejected with a clear error.
 */
internal fun toSerializedRegex(pattern: Pattern): String {
    val flags = pattern.flags()
    if ((flags and Pattern.CANON_EQ) != 0) {
        throw IllegalArgumentException(
            "aboutLibraries.library.exclusionPatterns: Pattern.CANON_EQ is not supported because it has no inline regex flag equivalent and cannot be round-tripped across the configuration cache. Rewrite the pattern without CANON_EQ or normalise input manually."
        )
    }
    val body = if ((flags and Pattern.LITERAL) != 0) Pattern.quote(pattern.pattern()) else pattern.pattern()
    val inlineFlags = buildString {
        if ((flags and Pattern.UNIX_LINES) != 0) append('d')
        if ((flags and Pattern.CASE_INSENSITIVE) != 0) append('i')
        if ((flags and Pattern.COMMENTS) != 0) append('x')
        if ((flags and Pattern.MULTILINE) != 0) append('m')
        if ((flags and Pattern.DOTALL) != 0) append('s')
        if ((flags and Pattern.UNICODE_CASE) != 0) append('u')
        if ((flags and Pattern.UNICODE_CHARACTER_CLASS) != 0) append('U')
    }
    return if (inlineFlags.isEmpty()) body else "(?$inlineFlags)$body"
}
