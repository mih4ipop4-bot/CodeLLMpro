package ro.codellm.pro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelCatalogTest {

    @Test
    fun catalogHasUniqueIdsAndFiles() {
        assertEquals(
            ModelCatalog.models.size,
            ModelCatalog.models.map { it.id }.toSet().size
        )
        assertEquals(
            ModelCatalog.models.size,
            ModelCatalog.models.map { it.fileName }.toSet().size
        )
    }

    @Test
    fun defaultModelKeepsStage1FileForMigration() {
        val model = ModelCatalog.defaultModel
        assertEquals("qwen2.5-coder-1.5b", model.id)
        assertEquals(ModelConfig.MODEL_FILE_NAME, model.fileName)
        assertEquals(ModelConfig.MODEL_SIZE_BYTES, model.sizeBytes)
        assertEquals(ModelConfig.MODEL_SHA256, model.sha256)
    }

    @Test
    fun everyModelHasVerifiedShape() {
        ModelCatalog.models.forEach { model ->
            assertTrue(model.url.startsWith("https://huggingface.co/Qwen/"))
            assertTrue(model.url.endsWith(model.fileName))
            assertTrue(model.sizeBytes > 0)
            assertTrue(model.sha256.matches(Regex("[0-9a-f]{64}")))
            assertTrue(model.recommendedRamGb > 0)
        }
    }

    @Test
    fun verifiedSizesAndHashes() {
        // Verificate prin API-ul Hugging Face + HEAD, 31 decembrie 2026.
        val small = ModelCatalog.byId("qwen2.5-coder-0.5b")!!
        assertEquals(491_400_064L, small.sizeBytes)
        assertEquals(
            "1d9614638d18024d0fbb36575a15f1302a3adf044df10345688ec4f6e1c4ff32",
            small.sha256
        )
        val large = ModelCatalog.byId("qwen2.5-coder-3b")!!
        assertEquals(2_104_932_800L, large.sizeBytes)
        assertEquals(
            "724fb256bec1ff062b2f65e4569e871ad2e95ab2a3989723d1769c54294730b7",
            large.sha256
        )
    }

    @Test
    fun gatedModelsAreNotInDownloadableCatalog() {
        assertTrue(ModelCatalog.models.none { it.id.contains("gemma") })
        assertTrue(ModelCatalog.models.none { it.id.contains("llama-3.2") })
    }

    @Test
    fun resolveFallsBackToDefault() {
        assertEquals(ModelCatalog.defaultModel, ModelCatalog.resolve(null))
        assertEquals(ModelCatalog.defaultModel, ModelCatalog.resolve("necunoscut"))
        assertEquals(
            "qwen2.5-coder-3b",
            ModelCatalog.resolve("qwen2.5-coder-3b").id
        )
    }

    @Test
    fun ramWarningOnlyWhenDeviceBelowRecommended() {
        val large = ModelCatalog.byId("qwen2.5-coder-3b")!!
        assertTrue(ModelCatalog.exceedsDeviceRam(large, 4_000_000_000L))
        assertFalse(ModelCatalog.exceedsDeviceRam(large, 8_000_000_000L))
        assertFalse(ModelCatalog.exceedsDeviceRam(large, 0L))
    }

    @Test
    fun systemPromptUsesActiveModelName() {
        val prompt = ChatMlPrompt.build(
            listOf(true to "Ce model ești?"),
            ModelCatalog.byId("qwen2.5-coder-3b")!!.shortName
        )
        assertTrue(prompt.contains("modelul Qwen2.5-Coder 3B prin llama.cpp"))
    }
}
