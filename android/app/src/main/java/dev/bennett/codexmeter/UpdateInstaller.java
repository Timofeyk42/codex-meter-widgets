package dev.bennett.codexmeter;

import android.content.Context;

/** In-app APK installation is disabled. */
public final class UpdateInstaller {
    public interface ProgressListener { void onProgress(long downloaded, long total); }
    public static final class PreparedUpdate { private PreparedUpdate() {} }
    private UpdateInstaller() {}
    public static PreparedUpdate prepare(Context context, GitHubRelease release,
            ProgressListener listener) throws Exception {
        throw new UnsupportedOperationException("In-app APK installation is disabled");
    }
    public static int commit(Context context, PreparedUpdate update) throws Exception {
        throw new UnsupportedOperationException("In-app APK installation is disabled");
    }
}
