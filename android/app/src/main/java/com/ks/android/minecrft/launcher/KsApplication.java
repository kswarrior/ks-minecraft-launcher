package com.ks.android.minecrft.launcher;

import android.app.Application;
import android.content.res.AssetManager;

import java.io.File;

/**
 * Application host for the launcher and the Minecraft game activity.
 *
 * Normally this behaves like a standard Application. Before Minecraft's
 * activity is created, GameHostActivity installs a per-version
 * GameEnvironment so Context lookups performed by the game resolve to the
 * imported version's isolated storage and the game APK's assets. The
 * environment is cleared again when the game activity is destroyed.
 */
public class KsApplication extends Application {
    private static volatile KsApplication appContext;

    private static final class GameEnvironment {
        final AssetManager assets;
        final File filesDir;
        final File dataDir;
        final File cacheDir;
        final File externalFilesDir;
        final File obbDir;

        GameEnvironment(
                AssetManager assets,
                File filesDir,
                File dataDir,
                File cacheDir,
                File externalFilesDir,
                File obbDir) {
            this.assets = assets;
            this.filesDir = filesDir;
            this.dataDir = dataDir;
            this.cacheDir = cacheDir;
            this.externalFilesDir = externalFilesDir;
            this.obbDir = obbDir;
        }
    }

    private static volatile GameEnvironment gameEnvironment;

    @Override
    public void onCreate() {
        super.onCreate();
        appContext = this;
    }

    public static KsApplication getAppContext() {
        return appContext;
    }

    static void installGameEnvironment(
            AssetManager assets,
            File filesDir,
            File dataDir,
            File cacheDir,
            File externalFilesDir,
            File obbDir) {
        ensureDir(filesDir, "files");
        ensureDir(dataDir, "data");
        ensureDir(cacheDir, "cache");
        ensureDir(externalFilesDir, "external files");
        ensureDir(obbDir, "obb");
        gameEnvironment = new GameEnvironment(
                assets, filesDir, dataDir, cacheDir, externalFilesDir, obbDir);
    }

    static void clearGameEnvironment() {
        gameEnvironment = null;
    }

    private static File ensureDir(File dir, String label) {
        if (dir == null) {
            throw new IllegalStateException("Missing " + label + " directory");
        }
        if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) {
            throw new IllegalStateException("Unable to create " + label + " directory: " + dir);
        }
        return dir;
    }

    private static File ensureDir(File dir) {
        if (dir != null && !dir.isDirectory()) {
            dir.mkdirs();
        }
        return dir;
    }

    @Override
    public AssetManager getAssets() {
        GameEnvironment env = gameEnvironment;
        if (env != null && env.assets != null) {
            return env.assets;
        }
        return super.getAssets();
    }

    @Override
    public File getFilesDir() {
        GameEnvironment env = gameEnvironment;
        return env != null ? env.filesDir : super.getFilesDir();
    }

    @Override
    public File getDataDir() {
        GameEnvironment env = gameEnvironment;
        return env != null ? env.dataDir : super.getDataDir();
    }

    @Override
    public File getCacheDir() {
        GameEnvironment env = gameEnvironment;
        return env != null ? env.cacheDir : super.getCacheDir();
    }

    @Override
    public File getExternalFilesDir(String type) {
        GameEnvironment env = gameEnvironment;
        if (env == null) {
            return super.getExternalFilesDir(type);
        }
        if (type == null || type.isEmpty()) {
            return env.externalFilesDir;
        }
        return ensureDir(new File(env.externalFilesDir, type));
    }

    @Override
    public File[] getExternalFilesDirs(String type) {
        if (gameEnvironment == null) {
            return super.getExternalFilesDirs(type);
        }
        return new File[] { getExternalFilesDir(type) };
    }

    @Override
    public File getExternalCacheDir() {
        GameEnvironment env = gameEnvironment;
        if (env == null) {
            return super.getExternalCacheDir();
        }
        return ensureDir(new File(env.externalFilesDir, "cache"));
    }

    @Override
    public File getObbDir() {
        GameEnvironment env = gameEnvironment;
        return env != null ? env.obbDir : super.getObbDir();
    }

    @Override
    public File getCodeCacheDir() {
        GameEnvironment env = gameEnvironment;
        if (env == null) {
            return super.getCodeCacheDir();
        }
        return ensureDir(new File(env.cacheDir, "code_cache"));
    }

    @Override
    public File getNoBackupFilesDir() {
        GameEnvironment env = gameEnvironment;
        if (env == null) {
            return super.getNoBackupFilesDir();
        }
        return ensureDir(new File(env.filesDir, "no_backup"));
    }

    @Override
    public File getDatabasePath(String name) {
        GameEnvironment env = gameEnvironment;
        if (env == null) {
            return super.getDatabasePath(name);
        }
        File dbDir = ensureDir(new File(env.dataDir, "databases"));
        return new File(dbDir, name);
    }

    @Override
    public File getDir(String name, int mode) {
        GameEnvironment env = gameEnvironment;
        if (env == null) {
            return super.getDir(name, mode);
        }
        return ensureDir(new File(env.dataDir, "app_" + name));
    }
}
