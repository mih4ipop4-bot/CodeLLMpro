package ro.codellm.pro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelConfigTest {
    @Test
    fun modelUrlPointsToOfficialQwenRepo() {
        assertTrue(ModelConfig.MODEL_URL.startsWith("https://huggingface.co/Qwen/"))
        assertTrue(ModelConfig.MODEL_URL.endsWith(ModelConfig.MODEL_FILE_NAME))
    }

    @Test
    fun modelSizeIsExact() {
        assertEquals(1_117_320_768L, ModelConfig.MODEL_SIZE_BYTES)
    }
}
