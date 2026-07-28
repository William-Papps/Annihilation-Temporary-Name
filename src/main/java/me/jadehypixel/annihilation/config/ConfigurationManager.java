package me.jadehypixel.annihilation.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Extracts, validates and atomically publishes the complete operator configuration bundle.
 * Runtime systems should consume the published snapshot or typed services derived from it.
 */
public final class ConfigurationManager {
    private final Path dataDirectory;
    private final ClassLoader resourceLoader;
    private final Logger logger;
    private final List<ConfigurationFileSpec> files;
    private final List<ConfigurationValidator> validators;
    private final Clock clock;
    private final AtomicReference<ConfigurationSnapshot> active = new AtomicReference<>();

    public ConfigurationManager(Path dataDirectory, ClassLoader resourceLoader, Logger logger) {
        this(dataDirectory, resourceLoader, logger, ConfigurationCatalog.standardFiles(),
                ConfigurationValidators.standard(), Clock.systemUTC());
    }

    ConfigurationManager(
            Path dataDirectory,
            ClassLoader resourceLoader,
            Logger logger,
            List<ConfigurationFileSpec> files,
            List<ConfigurationValidator> validators,
            Clock clock) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory").toAbsolutePath().normalize();
        this.resourceLoader = Objects.requireNonNull(resourceLoader, "resourceLoader");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.files = List.copyOf(files);
        this.validators = List.copyOf(validators);
        this.clock = Objects.requireNonNull(clock, "clock");
        if (this.files.isEmpty()) {
            throw new IllegalArgumentException("At least one configuration file is required");
        }
        long uniquePaths = this.files.stream().map(ConfigurationFileSpec::path).distinct().count();
        if (uniquePaths != this.files.size()) {
            throw new IllegalArgumentException("Configuration file paths must be unique");
        }
    }

    /** Loads the first snapshot after extracting missing defaults. */
    public ConfigurationReloadResult initialize() {
        if (active.get() != null) {
            throw new IllegalStateException("Configuration manager is already initialized");
        }
        List<ConfigurationProblem> problems = new ArrayList<>();
        new ConfigurationBundleMigrator(dataDirectory, resourceLoader, clock)
                .migrateIfRequired(problems);
        extractMissingDefaults(problems);
        Candidate candidate = loadCandidate(1L, problems);
        if (hasErrors(problems) || candidate.snapshot == null) {
            logProblems(problems);
            return new ConfigurationReloadResult(false, 0L, problems, Set.of());
        }
        active.set(candidate.snapshot);
        logProblems(problems);
        return new ConfigurationReloadResult(true, 1L, problems,
                EnumSet.allOf(ReloadCategory.class));
    }

    /** Builds and validates a complete candidate before one atomic active-snapshot swap. */
    public ConfigurationReloadResult reload() {
        ConfigurationSnapshot previous = active.get();
        if (previous == null) {
            throw new IllegalStateException("Configuration manager has not been initialized");
        }
        List<ConfigurationProblem> problems = new ArrayList<>();
        extractMissingDefaults(problems);
        Candidate candidate = loadCandidate(previous.revision() + 1L, problems);
        if (hasErrors(problems) || candidate.snapshot == null) {
            logProblems(problems);
            return new ConfigurationReloadResult(false, previous.revision(), problems, Set.of());
        }

        Set<ReloadCategory> changed = changedCategories(previous, candidate.snapshot);
        active.set(candidate.snapshot);
        logProblems(problems);
        return new ConfigurationReloadResult(true, candidate.snapshot.revision(), problems, changed);
    }

    /** Validates a complete candidate and reports its changes without publishing it. */
    public ConfigurationReloadResult validate() {
        ConfigurationSnapshot previous = active.get();
        if (previous == null) {
            throw new IllegalStateException("Configuration manager has not been initialized");
        }
        List<ConfigurationProblem> problems = new ArrayList<>();
        extractMissingDefaults(problems);
        Candidate candidate = loadCandidate(previous.revision() + 1L, problems);
        if (hasErrors(problems) || candidate.snapshot == null) {
            logProblems(problems);
            return new ConfigurationReloadResult(false, previous.revision(), problems, Set.of());
        }
        logProblems(problems);
        return new ConfigurationReloadResult(true, previous.revision(), problems,
                changedCategories(previous, candidate.snapshot));
    }

    public ConfigurationSnapshot active() {
        ConfigurationSnapshot snapshot = active.get();
        if (snapshot == null) {
            throw new IllegalStateException("Configuration manager has not been initialized");
        }
        return snapshot;
    }

    public List<ConfigurationFileSpec> files() {
        ConfigurationSnapshot snapshot = active.get();
        if (snapshot == null) {
            return files;
        }
        return snapshot.documents().values().stream()
                .map(ConfigurationDocument::spec)
                .toList();
    }

    private Candidate loadCandidate(long revision, List<ConfigurationProblem> problems) {
        Map<String, ConfigurationDocument> documents = new LinkedHashMap<>();
        List<ConfigurationFileSpec> candidateFiles = candidateFiles(problems);
        for (ConfigurationFileSpec spec : candidateFiles) {
            Map<String, Object> defaults = loadResource(spec, problems);
            Map<String, Object> operator = loadDisk(spec, problems);
            if (defaults == null || operator == null) {
                continue;
            }
            validateVersion(spec, operator, problems);
            validateKnownKeysAndTypes(spec, defaults, operator, problems);
            documents.put(spec.path(), new ConfigurationDocument(spec, merge(defaults, operator)));
        }
        if (documents.size() != candidateFiles.size()) {
            return new Candidate(null);
        }

        ConfigurationSnapshot snapshot = new ConfigurationSnapshot(
                revision, Instant.now(clock), documents);
        for (ConfigurationValidator validator : validators) {
            try {
                validator.validate(snapshot, problems);
            } catch (RuntimeException exception) {
                problems.add(ConfigurationProblem.error("<bundle>", "<validator>",
                        "Validator failed unexpectedly: " + exception.getMessage()));
                logger.log(Level.WARNING, "Configuration validator failed", exception);
            }
        }
        return new Candidate(snapshot);
    }

    private List<ConfigurationFileSpec> candidateFiles(
            List<ConfigurationProblem> problems
    ) {
        ConfigurationFileSpec registrySpec = files.stream()
                .filter(spec -> spec.path().equals("maps.yml"))
                .findFirst()
                .orElse(null);
        if (registrySpec == null) {
            return files;
        }
        Map<String, Object> defaults = loadResource(registrySpec, problems);
        Map<String, Object> operator = loadDisk(registrySpec, problems);
        if (defaults == null || operator == null) {
            return files;
        }
        Map<String, Object> merged = merge(defaults, operator);
        Object mapsValue = merged.get("maps");
        if (!(mapsValue instanceof Map<?, ?> maps)) {
            return files;
        }

        LinkedHashMap<String, ConfigurationFileSpec> discovered =
                new LinkedHashMap<>();
        files.forEach(spec -> discovered.put(spec.path(), spec));
        for (Map.Entry<?, ?> entry : maps.entrySet()) {
            if (!(entry.getValue() instanceof Map<?, ?> mapEntry)) {
                continue;
            }
            Object fileValue = mapEntry.get("file");
            if (!(fileValue instanceof String path)) {
                continue;
            }
            try {
                ConfigurationFileSpec spec = new ConfigurationFileSpec(
                        path, 1, ReloadCategory.RESTART);
                if (!path.startsWith("maps/")) {
                    throw new IllegalArgumentException(
                            "Registered map files must be inside maps/");
                }
                discovered.putIfAbsent(path, spec);
            } catch (IllegalArgumentException exception) {
                problems.add(ConfigurationProblem.error(
                        "maps.yml",
                        "maps." + entry.getKey() + ".file",
                        exception.getMessage()));
            }
        }
        return List.copyOf(discovered.values());
    }

    private void extractMissingDefaults(List<ConfigurationProblem> problems) {
        try {
            Files.createDirectories(dataDirectory);
        } catch (IOException exception) {
            problems.add(ConfigurationProblem.error("<bundle>", "<root>",
                    "Could not create configuration directory: " + exception.getMessage()));
            return;
        }

        for (ConfigurationFileSpec spec : files) {
            Path target;
            try {
                target = resolve(spec.path());
            } catch (IllegalArgumentException exception) {
                problems.add(ConfigurationProblem.error(spec.path(), "<root>", exception.getMessage()));
                continue;
            }
            if (Files.exists(target)) {
                continue;
            }
            try (InputStream input = resourceLoader.getResourceAsStream(spec.path())) {
                if (input == null) {
                    problems.add(ConfigurationProblem.error(spec.path(), "<root>",
                            "Packaged default resource is missing"));
                    continue;
                }
                Files.createDirectories(target.getParent());
                Path temporary = Files.createTempFile(target.getParent(), target.getFileName().toString(), ".tmp");
                try {
                    Files.copy(input, temporary, StandardCopyOption.REPLACE_EXISTING);
                    moveAtomically(temporary, target);
                } finally {
                    Files.deleteIfExists(temporary);
                }
            } catch (IOException exception) {
                problems.add(ConfigurationProblem.error(spec.path(), "<root>",
                        "Could not extract packaged default: " + exception.getMessage()));
            }
        }
    }

    private Map<String, Object> loadResource(
            ConfigurationFileSpec spec, List<ConfigurationProblem> problems) {
        try (InputStream input = resourceLoader.getResourceAsStream(spec.path())) {
            if (input == null) {
                if (isDynamicMapFile(spec) && Files.isRegularFile(resolve(spec.path()))) {
                    return loadDisk(spec, problems);
                }
                problems.add(ConfigurationProblem.error(spec.path(), "<root>",
                        "Packaged default resource is missing"));
                return null;
            }
            try (Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
                return loadYaml(spec.path(), reader);
            }
        } catch (IOException | InvalidConfigurationException exception) {
            problems.add(ConfigurationProblem.error(spec.path(), "<root>",
                    "Packaged default is invalid: " + exception.getMessage()));
            return null;
        }
    }

    private boolean isDynamicMapFile(ConfigurationFileSpec spec) {
        return spec.path().startsWith("maps/")
                && files.stream().noneMatch(base -> base.path().equals(spec.path()));
    }

    private Map<String, Object> loadDisk(
            ConfigurationFileSpec spec, List<ConfigurationProblem> problems) {
        Path path = resolve(spec.path());
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return loadYaml(spec.path(), reader);
        } catch (IOException | InvalidConfigurationException exception) {
            problems.add(ConfigurationProblem.error(spec.path(), "<root>",
                    "Could not parse operator file: " + exception.getMessage()));
            return null;
        }
    }

    private static Map<String, Object> loadYaml(String name, Reader reader)
            throws IOException, InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(reader);
        return sectionValues(yaml);
    }

    private static Map<String, Object> sectionValues(ConfigurationSection section) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (String key : section.getKeys(false)) {
            Object value = section.get(key);
            if (value instanceof ConfigurationSection child) {
                values.put(key, sectionValues(child));
            } else if (value instanceof List<?> list) {
                values.put(key, copyList(list));
            } else {
                values.put(key, value);
            }
        }
        return values;
    }

    private static List<Object> copyList(List<?> source) {
        List<Object> copy = new ArrayList<>(source.size());
        for (Object value : source) {
            if (value instanceof ConfigurationSection child) {
                copy.add(sectionValues(child));
            } else if (value instanceof Map<?, ?> map) {
                Map<String, Object> child = new LinkedHashMap<>();
                map.forEach((key, element) -> child.put(String.valueOf(key), element));
                copy.add(child);
            } else {
                copy.add(value);
            }
        }
        return copy;
    }

    private static void validateVersion(
            ConfigurationFileSpec spec,
            Map<String, Object> values,
            List<ConfigurationProblem> problems) {
        Object versionValue = values.get("config-version");
        if (!(versionValue instanceof Number number)
                || !Double.isFinite(number.doubleValue())
                || Double.compare(number.doubleValue(), number.intValue()) != 0) {
            problems.add(ConfigurationProblem.error(spec.path(), "config-version",
                    "Expected an integer schema version"));
            return;
        }
        int version = number.intValue();
        if (version < 1) {
            problems.add(ConfigurationProblem.error(spec.path(), "config-version",
                    "Schema version must be positive"));
        } else if (version > spec.currentVersion()) {
            problems.add(ConfigurationProblem.error(spec.path(), "config-version",
                    "File version " + version + " is newer than supported version " + spec.currentVersion()));
        } else if (version < spec.currentVersion()) {
            problems.add(ConfigurationProblem.error(spec.path(), "config-version",
                    "File version " + version + " requires migration to " + spec.currentVersion()));
        }
    }

    private static void validateKnownKeysAndTypes(
            ConfigurationFileSpec spec,
            Map<String, Object> defaults,
            Map<String, Object> operator,
            List<ConfigurationProblem> problems) {
        Map<String, Object> defaultLeaves = new HashMap<>();
        Map<String, Object> operatorLeaves = new HashMap<>();
        flatten("", defaults, defaultLeaves);
        flatten("", operator, operatorLeaves);
        operatorLeaves.forEach((path, value) -> {
            if (!defaultLeaves.containsKey(path)
                    && !knownDynamicKey(spec.path(), path)) {
                problems.add(ConfigurationProblem.warning(spec.path(), path,
                        "Unknown key; it is retained but no runtime consumer is guaranteed"));
                return;
            }
            if (!defaultLeaves.containsKey(path)) {
                return;
            }
            Object expected = defaultLeaves.get(path);
            if (!compatibleType(expected, value)) {
                problems.add(ConfigurationProblem.error(spec.path(), path,
                        "Expected " + typeName(expected) + " but found " + typeName(value)));
            }
        });
    }

    private static boolean knownDynamicKey(String file, String path) {
        if (!file.startsWith("maps/")) {
            return false;
        }
        return path.matches(
                "protected-regions\\.[a-z0-9_-]{1,40}\\.(minimum|maximum)\\.(x|y|z)");
    }

    private static boolean compatibleType(Object expected, Object actual) {
        if (expected == null || actual == null) {
            return expected == actual;
        }
        if (expected instanceof Number) {
            return actual instanceof Number;
        }
        if (expected instanceof Map) {
            return actual instanceof Map;
        }
        if (expected instanceof List) {
            return actual instanceof List;
        }
        return expected.getClass().isInstance(actual);
    }

    private static String typeName(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof Number) {
            return "number";
        }
        if (value instanceof Map) {
            return "section";
        }
        if (value instanceof List) {
            return "list";
        }
        return value.getClass().getSimpleName().toLowerCase();
    }

    private static void flatten(String prefix, Map<String, Object> source, Map<String, Object> output) {
        source.forEach((key, value) -> {
            String path = prefix.isEmpty() ? key : prefix + "." + key;
            if (value instanceof Map<?, ?> map && !map.isEmpty()) {
                Map<String, Object> child = new LinkedHashMap<>();
                map.forEach((childKey, childValue) -> child.put(String.valueOf(childKey), childValue));
                flatten(path, child, output);
            } else {
                output.put(path, value);
            }
        });
    }

    private static Map<String, Object> merge(Map<String, Object> defaults, Map<String, Object> operator) {
        Map<String, Object> merged = deepCopy(defaults);
        operator.forEach((key, value) -> {
            Object existing = merged.get(key);
            if (existing instanceof Map<?, ?> existingMap && value instanceof Map<?, ?> overrideMap) {
                merged.put(key, merge(stringMap(existingMap), stringMap(overrideMap)));
            } else {
                merged.put(key, deepCopyValue(value));
            }
        });
        return merged;
    }

    private static Map<String, Object> deepCopy(Map<String, Object> source) {
        Map<String, Object> copy = new LinkedHashMap<>();
        source.forEach((key, value) -> copy.put(key, deepCopyValue(value)));
        return copy;
    }

    private static Object deepCopyValue(Object value) {
        if (value instanceof Map<?, ?> map) {
            return deepCopy(stringMap(map));
        }
        if (value instanceof List<?> list) {
            List<Object> copy = new ArrayList<>(list.size());
            list.forEach(element -> copy.add(deepCopyValue(element)));
            return copy;
        }
        return value;
    }

    private static Map<String, Object> stringMap(Map<?, ?> source) {
        Map<String, Object> result = new LinkedHashMap<>();
        source.forEach((key, value) -> result.put(String.valueOf(key), value));
        return result;
    }

    private Path resolve(String relative) {
        Path path = dataDirectory.resolve(relative).normalize();
        if (!path.startsWith(dataDirectory)) {
            throw new IllegalArgumentException("Configuration path escapes the plugin data directory");
        }
        return path;
    }

    private static void moveAtomically(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ignored) {
            Files.move(source, target);
        }
    }

    private static boolean hasErrors(List<ConfigurationProblem> problems) {
        return problems.stream().anyMatch(problem ->
                problem.severity() == ConfigurationProblem.Severity.ERROR);
    }

    private static Set<ReloadCategory> changedCategories(
            ConfigurationSnapshot previous, ConfigurationSnapshot candidate) {
        EnumSet<ReloadCategory> categories = EnumSet.noneOf(ReloadCategory.class);
        candidate.documents().forEach((path, document) -> {
            ConfigurationDocument old = previous.documents().get(path);
            if (!document.equals(old)) {
                categories.add(document.spec().reloadCategory());
            }
        });
        return categories;
    }

    private void logProblems(List<ConfigurationProblem> problems) {
        for (ConfigurationProblem problem : problems) {
            Level level = problem.severity() == ConfigurationProblem.Severity.ERROR
                    ? Level.SEVERE : Level.WARNING;
            logger.log(level, problem.formatted());
        }
    }

    private record Candidate(ConfigurationSnapshot snapshot) {
    }
}
