package id.unduhin.app

import org.junit.Assert.*
import org.junit.Test

class UpdaterTest {
    private val sums = "aaa111  yt-dlp_macos\nbbb222  yt-dlp\nccc333 *yt-dlp.exe\n"
    @Test fun picksExactName() {
        assertEquals("bbb222", Updater.sha256For(sums, "yt-dlp"))
        assertEquals("ccc333", Updater.sha256For(sums, "yt-dlp.exe"))
        assertNull(Updater.sha256For(sums, "nope"))
    }
    @Test fun sha256Known() =
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", Updater.sha256(ByteArray(0)))
}
