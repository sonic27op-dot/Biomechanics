package com.example

import com.example.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BiomechanicsDatasetTest {

    @Test
    fun muscleAudit_hasExactly66UniqueMusclesAndZeroMissing() {
        val audit = computeMuscleAudit()
        assertEquals(66, audit.totalCount)
        assertEquals(66, audit.uniqueCount)
        assertEquals(0, audit.missingCount)
        assertTrue("Duplicate IDs found: ${audit.duplicateIds}", audit.duplicateIds.isEmpty())

        assertEquals(4, audit.byRegion[MuscleRegion.PELVIC_FLOOR]?.size)
        assertEquals(3, audit.byRegion[MuscleRegion.ILIOPSOAS]?.size)
        assertEquals(10, audit.byRegion[MuscleRegion.GLUTEAL_ROTATORS]?.size)
        assertEquals(6, audit.byRegion[MuscleRegion.ANTERIOR_THIGH]?.size)
        assertEquals(5, audit.byRegion[MuscleRegion.MEDIAL_THIGH]?.size)
        assertEquals(4, audit.byRegion[MuscleRegion.POSTERIOR_THIGH]?.size)
        assertEquals(4, audit.byRegion[MuscleRegion.ANTERIOR_LEG]?.size)
        assertEquals(2, audit.byRegion[MuscleRegion.LATERAL_LEG]?.size)
        assertEquals(3, audit.byRegion[MuscleRegion.SUPERFICIAL_POSTERIOR_LEG]?.size)
        assertEquals(4, audit.byRegion[MuscleRegion.DEEP_POSTERIOR_LEG]?.size)
        assertEquals(2, audit.byRegion[MuscleRegion.DORSAL_FOOT]?.size)
        assertEquals(3, audit.byRegion[MuscleRegion.PLANTAR_LAYER_1]?.size)
        assertEquals(5, audit.byRegion[MuscleRegion.PLANTAR_LAYER_2]?.size)
        assertEquals(4, audit.byRegion[MuscleRegion.PLANTAR_LAYER_3]?.size)
        assertEquals(7, audit.byRegion[MuscleRegion.PLANTAR_LAYER_4]?.size)
    }

    @Test
    fun genuVarum_labelsMedialCompressionAndLateralTension() {
        val gv = ALL_MOVEMENTS.first { it.id == "knee_genu_varum" }
        val primary = gv.structures.first { it.isPrimary }
        assertEquals("Medial compartment", primary.displayName)
        assertEquals(MuscleStateType.UNDER_COMPRESSION, primary.state)
        assertTrue(primary.namedOnly)

        val lcl = gv.structures.first { it.displayName.contains("LCL") }
        val itBand = gv.structures.first { it.displayName.contains("Iliotibial") }
        val biceps = gv.structures.first { it.displayName.contains("Biceps femoris") }
        assertEquals(MuscleStateType.UNDER_TENSION, lcl.state)
        assertEquals(MuscleStateType.UNDER_TENSION, itBand.state)
        assertEquals(MuscleStateType.UNDER_TENSION, biceps.state)
    }

    @Test
    fun allMovements_haveValidMuscleReferences() {
        val all = ALL_MOVEMENTS + PREVIEW_DORSAL_INTEROSSEI + PREVIEW_SARTORIUS
        all.forEach { mv ->
            mv.structures.forEach { st ->
                if (st.muscleId != null) {
                    assertTrue(
                        "Movement ${mv.id} references unknown muscleId ${st.muscleId}",
                        MUSCLE_BY_ID.containsKey(st.muscleId)
                    )
                }
            }
        }
    }

    @Test
    fun meshSlotCatalog_autoMatchesBonesMusclesAndFmaIds() {
        assertEquals(66, MeshSlotCatalog.MUSCLE_SLOTS.size)
        assertEquals("pelvis", MeshSlotCatalog.matchSlot("FMA16585_Pelvis.glb", emptyList())?.id)
        assertEquals("femur_l", MeshSlotCatalog.matchSlot("left_femur.glb", emptyList())?.id)
        assertEquals("femur_r", MeshSlotCatalog.matchSlot("femur_R.gltf", emptyList())?.id)
        assertEquals("tibia_l", MeshSlotCatalog.matchSlot("bodyparts3d_model.glb", listOf("Tibia_Left"))?.id)
        assertEquals("puborectalis", MeshSlotCatalog.matchSlot("FMA21931.glb", emptyList())?.id)
        assertEquals("gluteus_medius", MeshSlotCatalog.matchSlot("Gluteus Medius.gltf", emptyList())?.id)
        assertEquals("dorsal_interosseous_1", MeshSlotCatalog.matchSlot("1st_dorsal_interosseous.glb", emptyList())?.id)
        assertEquals("sartorius", MeshSlotCatalog.matchSlot("custom.glb", listOf("FMA22353"))?.id)
    }

    @Test
    fun tutorContext_preservesGenuVarumCompressionVsTensionAndDynamicChips() {
        val gv = ALL_MOVEMENTS.first { it.id == "knee_genu_varum" }
        val ctxNone = com.example.ai.buildTutorContext(
            screen = AppScreen.Simulation(gv),
            activeMovement = gv,
            progress = 0.5f,
            isPlaying = true,
            selectedStructureId = null
        )
        val sysPrompt = ctxNone.toSystemInstruction()
        assertTrue(sysPrompt.contains("Medial compartment"))
        assertTrue(sysPrompt.contains("under compression"))
        assertTrue(sysPrompt.contains("under tension"))
        val pathoChips = com.example.ai.buildQuickAskChips(ctxNone)
        assertTrue(pathoChips.any { it.contains("Compression vs. tension") })

        val bicepsStruct = gv.structures.first { it.displayName.contains("Biceps femoris") }
        val ctxSelected = com.example.ai.buildTutorContext(
            screen = AppScreen.Simulation(gv),
            activeMovement = gv,
            progress = 0.75f,
            isPlaying = false,
            selectedStructureId = bicepsStruct.id
        )
        assertTrue(ctxSelected.badgeSummary.contains("Genu varum"))
        assertTrue(ctxSelected.badgeSummary.contains("Biceps femoris"))
        val selChips = com.example.ai.buildQuickAskChips(ctxSelected)
        assertTrue(selChips.any { it.contains("Innervation & blood supply") })
        assertTrue(selChips.any { it.contains("under tension") })
    }

    @Test
    fun sanitizedChatHistory_enforcesAlternatingUserModelTurns() {
        val raw = listOf(
            com.example.ai.TutorChatMessage("m0", isUser = false, text = "orphan model"),
            com.example.ai.TutorChatMessage("u1", isUser = true, text = "first question"),
            com.example.ai.TutorChatMessage("u2", isUser = true, text = "second after fail"),
            com.example.ai.TutorChatMessage("m1", isUser = false, text = "answer one"),
            com.example.ai.TutorChatMessage("u3", isUser = true, text = "blank next"),
            com.example.ai.TutorChatMessage("m2", isUser = false, text = "   "),
            com.example.ai.TutorChatMessage("u4", isUser = true, text = "trailing unanswered")
        )
        val clean = com.example.ai.buildSanitizedChatHistory(raw, maxMessages = 12)
        assertEquals(2, clean.size)
        assertEquals("u2", clean[0].id)
        assertTrue(clean[0].isUser)
        assertEquals("m1", clean[1].id)
        assertTrue(!clean[1].isUser)

        // When window slicing starts on a model turn, it drops that leading model turn
        val many = (0 until 15).map { idx ->
            com.example.ai.TutorChatMessage("id$idx", isUser = idx % 2 == 0, text = "msg $idx")
        }
        val sliced = com.example.ai.buildSanitizedChatHistory(many, maxMessages = 6)
        assertTrue(sliced.isNotEmpty())
        assertTrue(sliced.first().isUser)
        assertTrue(!sliced.last().isUser)
        for (i in 1 until sliced.size) {
            assertTrue(sliced[i].isUser != sliced[i - 1].isUser)
        }
    }
}
