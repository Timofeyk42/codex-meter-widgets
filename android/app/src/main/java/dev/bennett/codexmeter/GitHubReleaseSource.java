package dev.bennett.codexmeter;

/** Canonical production repository used for release discovery and project links. */
public final class GitHubReleaseSource {
    public static final String REPOSITORY_URL =
            "https://github.com/Timofeyk42/codex-meter-widgets"; // pragma: allowlist secret
    public static final String RELEASES_API_URL =
            "https://api.github.com/repos/Timofeyk42/codex-meter-widgets/releases?per_page=30"; // pragma: allowlist secret

    private GitHubReleaseSource() {
    }
}
