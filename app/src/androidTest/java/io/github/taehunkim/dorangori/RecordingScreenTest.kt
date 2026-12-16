package io.github.taehunkim.dorangori

import android.os.SystemClock
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class RecordingScreenTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun opensIncomingRecordingWithTranscriptAndPlayback() {
        val app = rule.activity.application as DorangoriApp
        val c = app.container
        val context = rule.activity
        val capture = InstrumentationRegistry.getArguments().getString("capture") == "true"
        fun hold() { if (capture) SystemClock.sleep(2_800) }
        val audio = File(Storage.dir(app), "dorangori_20991230_100000.m4a")
        val text = "Meet at the north pier at nine. Bring the field notebook and take the coastal path."
        // MediaPlayer sniffs this short silent PCM fixture. No microphone or speech model is required.
        val samples = 16_000 * 4
        val pcm = ByteBuffer.allocate(44 + samples * 2).order(ByteOrder.LITTLE_ENDIAN)
        pcm.put("RIFF".encodeToByteArray()).putInt(36 + samples * 2).put("WAVEfmt ".encodeToByteArray())
        pcm.putInt(16).putShort(1).putShort(1).putInt(16_000).putInt(32_000).putShort(2).putShort(16)
        pcm.put("data".encodeToByteArray()).putInt(samples * 2)
        audio.writeBytes(pcm.array())

        val id = runBlocking {
            checkNotNull(c.repo.register(audio.name, System.currentTimeMillis())).also {
                c.dao.setDuration(it, 4_000)
                c.dao.setResult(it, text, "[]", "fixture", 1)
            }
        }
        try {
            val row = rule.onNodeWithText(text)
            rule.waitUntil(10_000) { runCatching { row.assertIsDisplayed() }.isSuccess }
            hold()
            row.performClick()
            rule.onNodeWithText(context.getString(R.string.transcript_heading)).assertIsDisplayed()
            rule.onNodeWithText(text).assertIsDisplayed()
            rule.onNodeWithContentDescription(context.getString(R.string.play)).performClick()
            rule.onNodeWithContentDescription(context.getString(R.string.pause)).assertIsDisplayed()
            hold()
            rule.onNodeWithText(context.getString(R.string.action_save_jogakbo)).performScrollTo().assertIsDisplayed()
            hold()
        } finally { runBlocking { c.repo.delete(listOf(id)) } }
    }
}
