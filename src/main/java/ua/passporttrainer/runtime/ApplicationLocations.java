package ua.passporttrainer.runtime;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;

/** External read-only content and writable per-user application-data locations. */
public record ApplicationLocations(
        Path cataloguePath,
        Path passportAssetsRoot,
        Path applicationDatabasePath,
        Path managedMediaRoot
) {

    public static final String CATALOGUE_PATH_PROPERTY = "passporttrainer.catalogue.path";
    public static final String ASSETS_ROOT_PROPERTY = "passporttrainer.assets.root";
    public static final String APPLICATION_DATABASE_PATH_PROPERTY =
            "passporttrainer.application.database.path";
    public static final String MANAGED_MEDIA_ROOT_PROPERTY =
            "passporttrainer.application.media.root";

    private static final Path DEFAULT_CATALOGUE_PATH =
            Path.of("data", "passport-catalogue", "passport-catalogue.sqlite");
    private static final Path DEFAULT_ASSETS_ROOT = Path.of("Зразки паспортних документів");

    public ApplicationLocations {
        cataloguePath = normalize(cataloguePath, "cataloguePath");
        passportAssetsRoot = normalize(passportAssetsRoot, "passportAssetsRoot");
        applicationDatabasePath = normalize(
                applicationDatabasePath, "applicationDatabasePath"
        );
        managedMediaRoot = normalize(managedMediaRoot, "managedMediaRoot");
        requireSeparateRoots(passportAssetsRoot, managedMediaRoot);
        requireWritableDatabaseSeparated(cataloguePath, passportAssetsRoot, applicationDatabasePath);
    }

    public static ApplicationLocations fromSystemProperties() {
        Path defaultDatabasePath = defaultApplicationDatabasePath(
                System.getProperty("os.name", ""),
                Path.of(System.getProperty("user.home", ".")),
                System.getenv("LOCALAPPDATA"),
                System.getenv("XDG_DATA_HOME")
        );
        Path databasePath = configuredPath(
                APPLICATION_DATABASE_PATH_PROPERTY,
                defaultDatabasePath
        );
        return new ApplicationLocations(
                configuredPath(CATALOGUE_PATH_PROPERTY, DEFAULT_CATALOGUE_PATH),
                configuredPath(ASSETS_ROOT_PROPERTY, DEFAULT_ASSETS_ROOT),
                databasePath,
                configuredPath(
                        MANAGED_MEDIA_ROOT_PROPERTY,
                        databasePath.resolveSibling("media")
                )
        );
    }

    static Path defaultApplicationDatabasePath(
            String operatingSystem,
            Path userHome,
            String localAppData,
            String xdgDataHome
    ) {
        Objects.requireNonNull(operatingSystem, "operatingSystem");
        Objects.requireNonNull(userHome, "userHome");
        String normalizedOperatingSystem = operatingSystem.toLowerCase(Locale.ROOT);
        if (normalizedOperatingSystem.startsWith("windows")) {
            Path root = pathOrDefault(
                    localAppData,
                    userHome.resolve(Path.of("AppData", "Local"))
            );
            return root.resolve(Path.of("PassportTrainer", "passport-trainer.sqlite"));
        }
        if (normalizedOperatingSystem.startsWith("mac")) {
            return userHome.resolve(
                    Path.of("Library", "Application Support", "PassportTrainer",
                            "passport-trainer.sqlite")
            );
        }
        Path root = pathOrDefault(
                xdgDataHome,
                userHome.resolve(Path.of(".local", "share"))
        );
        return root.resolve(Path.of("passport-trainer", "passport-trainer.sqlite"));
    }

    private static Path configuredPath(String property, Path defaultPath) {
        String value = System.getProperty(property);
        return value == null || value.isBlank() ? defaultPath : Path.of(value);
    }

    private static Path pathOrDefault(String configuredPath, Path defaultPath) {
        return configuredPath == null || configuredPath.isBlank()
                ? defaultPath
                : Path.of(configuredPath);
    }

    private static void requireSeparateRoots(Path passportAssetsRoot, Path managedMediaRoot) {
        Path realAssets = canonicalForContainment(passportAssetsRoot);
        Path realMedia = canonicalForContainment(managedMediaRoot);
        if (realMedia.startsWith(realAssets) || realAssets.startsWith(realMedia)) {
            throw new IllegalArgumentException(
                    "Managed media storage must not overlap passport source assets"
            );
        }
    }

    private static void requireWritableDatabaseSeparated(Path catalogue, Path assets, Path database) {
        Path realDatabase = canonicalForContainment(database);
        if (realDatabase.startsWith(canonicalForContainment(assets))
                || realDatabase.equals(canonicalForContainment(catalogue))) {
            throw new IllegalArgumentException("Application database must not overlap protected catalogue data");
        }
        try {
            if (Files.exists(database) && Files.exists(catalogue) && Files.isSameFile(database, catalogue)) {
                throw new IllegalArgumentException("Application database must not alias the read-only catalogue");
            }
        } catch (IOException exception) {
            throw new IllegalArgumentException("Cannot validate application database separation", exception);
        }
    }

    private static Path canonicalForContainment(Path path) {
        Path existing = path;
        while (existing != null && !Files.exists(existing)) {
            existing = existing.getParent();
        }
        if (existing == null) {
            return path;
        }
        try {
            return existing.toRealPath().resolve(existing.relativize(path)).normalize();
        } catch (IOException exception) {
            throw new IllegalArgumentException(
                    "Cannot validate application location: " + path,
                    exception
            );
        }
    }

    private static Path normalize(Path path, String name) {
        return Objects.requireNonNull(path, name).toAbsolutePath().normalize();
    }
}
