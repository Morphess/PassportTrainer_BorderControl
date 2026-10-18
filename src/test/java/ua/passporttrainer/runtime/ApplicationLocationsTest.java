package ua.passporttrainer.runtime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;

@ResourceLock("system-properties")
class ApplicationLocationsTest {
    @TempDir Path directory;

    @Test
    void rejectsWritableDatabaseInsideProtectedPassportTree() throws Exception {
        Path assets = Files.createDirectories(directory.resolve("passport-assets"));
        Path database = assets.resolve("application.sqlite");
        assertThrows(IllegalArgumentException.class, () -> new ApplicationLocations(
                directory.resolve("catalogue.sqlite"), assets, database, directory.resolve("media")));
        assertFalse(Files.exists(database));
    }

    @Test
    void rejectsWritableCatalogueFileAndItsHardLinkAlias() throws Exception {
        Path catalogue = Files.writeString(directory.resolve("catalogue.sqlite"), "protected-reference");
        Path assets = directory.resolve("assets");
        Path media = directory.resolve("media");
        assertThrows(IllegalArgumentException.class,
                () -> new ApplicationLocations(catalogue, assets, catalogue, media));
        Path alias = Files.createLink(directory.resolve("alias.sqlite"), catalogue);
        assertThrows(IllegalArgumentException.class,
                () -> new ApplicationLocations(catalogue, assets, alias, media));
    }

    @Test
    void rejectsDatabaseThroughPassportDirectorySymlink() throws Exception {
        Path assets = Files.createDirectories(directory.resolve("passport-assets"));
        Path alias = Files.createSymbolicLink(directory.resolve("asset-alias"), assets);
        assertThrows(IllegalArgumentException.class, () -> new ApplicationLocations(
                directory.resolve("catalogue.sqlite"), assets, alias.resolve("state.sqlite"), directory.resolve("media")));
    }


    @Test
    void usesRepositoryRelativeDevelopmentDefaults() {
        withProperties(null, null, null, null, () -> {
            ApplicationLocations locations = ApplicationLocations.fromSystemProperties();

            assertEquals(
                    Path.of("data", "passport-catalogue", "passport-catalogue.sqlite").toAbsolutePath().normalize(),
                    locations.cataloguePath()
            );
            assertEquals(
                    Path.of("Зразки паспортних документів").toAbsolutePath().normalize(),
                    locations.passportAssetsRoot()
            );
            assertEquals(
                    locations.applicationDatabasePath().resolveSibling("media"),
                    locations.managedMediaRoot()
            );
        });
    }

    @Test
    void systemPropertiesOverrideAllExternalLocations() {
        Path catalogue = Path.of("target", "configured-catalogue.sqlite");
        Path assets = Path.of("target", "configured-passport-assets");
        Path applicationDatabase = Path.of("target", "configured-application.sqlite");
        Path managedMedia = Path.of("target", "configured-admin-media");

        withProperties(
                catalogue.toString(),
                assets.toString(),
                applicationDatabase.toString(),
                managedMedia.toString(),
                () -> {
                    ApplicationLocations locations = ApplicationLocations.fromSystemProperties();

                    assertEquals(
                            catalogue.toAbsolutePath().normalize(),
                            locations.cataloguePath()
                    );
                    assertEquals(
                            assets.toAbsolutePath().normalize(),
                            locations.passportAssetsRoot()
                    );
                    assertEquals(
                            applicationDatabase.toAbsolutePath().normalize(),
                            locations.applicationDatabasePath()
                    );
                    assertEquals(
                            managedMedia.toAbsolutePath().normalize(),
                            locations.managedMediaRoot()
                    );
                }
        );
    }

    @Test
    void usesPlatformUserDataDirectoriesForApplicationDatabase() {
        Path home = Path.of("home");

        assertEquals(
                Path.of("local", "PassportTrainer", "passport-trainer.sqlite"),
                ApplicationLocations.defaultApplicationDatabasePath(
                        "Windows 11", home, "local", null
                )
        );
        assertEquals(
                Path.of("xdg", "passport-trainer", "passport-trainer.sqlite"),
                ApplicationLocations.defaultApplicationDatabasePath(
                        "Linux", home, null, "xdg"
                )
        );
        assertEquals(
                Path.of("home", ".local", "share", "passport-trainer",
                        "passport-trainer.sqlite"),
                ApplicationLocations.defaultApplicationDatabasePath(
                        "Linux", home, null, null
                )
        );
    }

    @Test
    void rejectsManagedMediaRootOverlappingPassportAssets() {
        Path assets = Path.of("target", "passport-assets").toAbsolutePath().normalize();

        assertThrows(
                IllegalArgumentException.class,
                () -> new ApplicationLocations(
                        Path.of("target", "catalogue.sqlite"),
                        assets,
                        Path.of("target", "application.sqlite"),
                        assets.resolve("admin-media")
                )
        );
    }

    private static void withProperties(
            String catalogue,
            String assets,
            String applicationDatabase,
            String managedMedia,
            Runnable assertion
    ) {
        String previousCatalogue = System.getProperty(ApplicationLocations.CATALOGUE_PATH_PROPERTY);
        String previousAssets = System.getProperty(ApplicationLocations.ASSETS_ROOT_PROPERTY);
        String previousApplicationDatabase = System.getProperty(
                ApplicationLocations.APPLICATION_DATABASE_PATH_PROPERTY
        );
        String previousManagedMedia = System.getProperty(
                ApplicationLocations.MANAGED_MEDIA_ROOT_PROPERTY
        );
        try {
            setOrClear(ApplicationLocations.CATALOGUE_PATH_PROPERTY, catalogue);
            setOrClear(ApplicationLocations.ASSETS_ROOT_PROPERTY, assets);
            setOrClear(
                    ApplicationLocations.APPLICATION_DATABASE_PATH_PROPERTY,
                    applicationDatabase
            );
            setOrClear(ApplicationLocations.MANAGED_MEDIA_ROOT_PROPERTY, managedMedia);
            assertion.run();
        } finally {
            setOrClear(ApplicationLocations.CATALOGUE_PATH_PROPERTY, previousCatalogue);
            setOrClear(ApplicationLocations.ASSETS_ROOT_PROPERTY, previousAssets);
            setOrClear(
                    ApplicationLocations.APPLICATION_DATABASE_PATH_PROPERTY,
                    previousApplicationDatabase
            );
            setOrClear(
                    ApplicationLocations.MANAGED_MEDIA_ROOT_PROPERTY,
                    previousManagedMedia
            );
        }
    }

    private static void setOrClear(String property, String value) {
        if (value == null) {
            System.clearProperty(property);
        } else {
            System.setProperty(property, value);
        }
    }
}
