import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import org.lavaelytraunfix.ModConfig;
import org.lavaelytraunfix.core.BindManager;
import org.lavaelytraunfix.core.ProfileManager;

/** Offline check for the 4.7.24 migration. Run in a fresh JVM without Minecraft. */
public final class MigrationCheck {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        Path temp = Files.createTempDirectory("vv-migration-");
        var loader = FabricLoader.getInstance();
        var setGameDir = loader.getClass().getDeclaredMethod("setGameDir", Path.class);
        setGameDir.setAccessible(true);
        setGameDir.invoke(loader, temp);
        Path dir = loader.getConfigDir();
        check(dir.startsWith(temp), "Expected isolated config");
        Path legacy = dir.resolve("vvvarioustweaks.properties");
        String sample = "activeProfileName=old\nmoveFixEnabled=true\nmoveFixMode=1\nauraRangeTenths=34\n"
                + "bind.killaura=82\nbindhold.killaura=true\nbind.zoom=90\nbindhold.zoom=true\n"
                + "zoomEnabled=true\nautoWalkEnabled=true\nfriends=Tester\n";
        Files.writeString(legacy, sample);
        check(ModConfig.activeProfileName.isEmpty(), "Legacy profile should not be active");
        check(ModConfig.moveFixEnabled && ModConfig.moveFixMode == 1, "MoveFix");
        check(ModConfig.auraRangeTenths == 34 && ModConfig.isFriend("Tester"), "Settings");
        check(BindManager.getAllModules().size() == 106, "Registry");
        check(BindManager.getBind("killaura") == 82 && BindManager.isHoldMode("killaura"), "Bind");
        check(BindManager.getBind("zoom") == 0 && !BindManager.isHoldMode("zoom"), "Stale bind");
        check("test".equals(ProfileManager.saveProfile("test")), "Save profile");
        check(Files.isRegularFile(dir.resolve("vvvarioustweaks_prep_profiles/test.properties")), "Profile path");
        check(Files.readString(legacy).equals(sample), "Original config changed");
        Properties saved = new Properties();
        try (var in = Files.newInputStream(dir.resolve("vvvarioustweaks-prep.properties"))) {
            saved.load(in);
        }
        check("1".equals(saved.getProperty("moveFixMode")), "MoveFix persistence");
        for (String key : new String[]{"autoWalkEnabled", "zoomEnabled", "bind.zoom", "bindhold.zoom"}) {
            check(!saved.containsKey(key), key);
        }
        System.out.println("MigrationCheck OK");
    }
}
