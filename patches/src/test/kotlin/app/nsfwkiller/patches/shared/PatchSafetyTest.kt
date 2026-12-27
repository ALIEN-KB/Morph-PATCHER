package app.nsfwkiller.patches.shared

import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11n
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction35c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction3rc
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatchSafetyTest {

    @Test
    fun isListAddCall_acceptsListAndCollectionAddOnly() {
        val listAdd = BuilderInstruction35c(
            Opcode.INVOKE_INTERFACE, 2, 0, 1, 0, 0, 0,
            ImmutableMethodReference("Ljava/util/List;", "add", listOf("Ljava/lang/Object;"), "Z")
        )
        val collectionAdd = BuilderInstruction35c(
            Opcode.INVOKE_INTERFACE, 2, 0, 1, 0, 0, 0,
            ImmutableMethodReference("Ljava/util/Collection;", "add", listOf("Ljava/lang/Object;"), "Z")
        )
        val indexedAdd = BuilderInstruction35c(
            Opcode.INVOKE_INTERFACE, 3, 0, 1, 2, 0, 0,
            ImmutableMethodReference("Ljava/util/List;", "add", listOf("I", "Ljava/lang/Object;"), "V")
        )
        val customHook = BuilderInstruction35c(
            Opcode.INVOKE_INTERFACE, 2, 0, 1, 0, 0, 0,
            ImmutableMethodReference("Lcom/example/Hook;", "add", listOf("Ljava/lang/Object;"), "Z")
        )
        val virtualListAdd = BuilderInstruction35c(
            Opcode.INVOKE_VIRTUAL, 2, 0, 1, 0, 0, 0,
            ImmutableMethodReference("Ljava/util/List;", "add", listOf("Ljava/lang/Object;"), "Z")
        )

        assertTrue(PatchSafety.isListAddCall(listAdd))
        assertTrue(PatchSafety.isListAddCall(collectionAdd))
        assertFalse(PatchSafety.isListAddCall(indexedAdd))
        assertFalse(PatchSafety.isListAddCall(customHook))
        assertFalse(PatchSafety.isListAddCall(virtualListAdd))
    }

    @Test
    fun extractSingleArgRegister_supportsStandardAndRangeInvokes() {
        val methodRef = ImmutableMethodReference(
            "Lkotlin/collections/CollectionsKt;", "build", listOf("Ljava/util/List;"), "Ljava/util/List;"
        )
        val standardInvoke = BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, 5, 0, 0, 0, 0, methodRef)
        val rangeInvoke = BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 18, 1, methodRef)
        val constInsn = BuilderInstruction11n(Opcode.CONST_4, 2, 0)

        assertEquals(5, PatchSafety.extractSingleArgRegister(standardInvoke))
        assertEquals(18, PatchSafety.extractSingleArgRegister(rangeInvoke))
        assertNull(PatchSafety.extractSingleArgRegister(constInsn))
    }
}
