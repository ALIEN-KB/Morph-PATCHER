package app.nsfwkiller.patches.shared

import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11n
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction35c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction3rc
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableFieldReference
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

    @Test
    fun findLockSwitchTriplet_findsShiftedTripletOnInstanceMethod() {
        // Instance method with 6 single-word params -> registerCount=10:
        // v0..v2 locals, v3=p0(this), v4=p1, v5=p2, v6=p3, v7=p4, v8=p5, v9=p6
        val impl = MutableMethodImplementation(10).apply {
            // Simulate a third-party patch prepending two instructions before our triplet.
            addInstruction(BuilderInstruction11n(Opcode.CONST_4, 0, 1))
            addInstruction(BuilderInstruction11n(Opcode.CONST_4, 1, 0))
            // Injected triplet: p1=0 (v4), p2=1 (v5), p3=0 (v6)
            addInstruction(BuilderInstruction11n(Opcode.CONST_4, 4, 0))
            addInstruction(BuilderInstruction11n(Opcode.CONST_4, 5, 1))
            addInstruction(BuilderInstruction11n(Opcode.CONST_4, 6, 0))
        }
        val method = ImmutableMethod(
            "Lcom/reddit/account/usersettings/SwitchKt;",
            "render",
            listOf("Z", "Z", "Z", "Ljava/lang/Object;", "Ljava/lang/Object;", "I")
                .map { ImmutableMethodParameter(it, emptySet(), null) },
            "V",
            AccessFlags.PUBLIC.value or AccessFlags.FINAL.value,
            emptySet(),
            emptySet(),
            impl
        )

        assertEquals(2 to 4, PatchSafety.findLockSwitchTriplet(method))
    }

    @Test
    fun findLockSwitchTriplet_handlesDoubleWordParametersAndMissingTriplet() {
        // Instance method with params (Z, Z, Z, J) -> paramWords = 5, registerCount = 8:
        // v0..v1 locals, v2=p0(this), v3=p1, v4=p2, v5=p3, v6..v7=p4(J)
        val impl = MutableMethodImplementation(8).apply {
            addInstruction(BuilderInstruction11n(Opcode.CONST_4, 3, 0))
            addInstruction(BuilderInstruction11n(Opcode.CONST_4, 4, 1))
            addInstruction(BuilderInstruction11n(Opcode.CONST_4, 5, 0))
        }
        val matchingMethod = ImmutableMethod(
            "Lcom/reddit/account/usersettings/SwitchKt;",
            "renderLong",
            listOf("Z", "Z", "Z", "J").map { ImmutableMethodParameter(it, emptySet(), null) },
            "V",
            AccessFlags.PUBLIC.value,
            emptySet(),
            emptySet(),
            impl
        )
        assertEquals(0 to 2, PatchSafety.findLockSwitchTriplet(matchingMethod))

        val emptyImpl = MutableMethodImplementation(8).apply {
            addInstruction(BuilderInstruction11n(Opcode.CONST_4, 3, 1))
            addInstruction(BuilderInstruction11n(Opcode.CONST_4, 4, 1))
            addInstruction(BuilderInstruction11n(Opcode.CONST_4, 5, 1))
        }
        val nonMatchingMethod = ImmutableMethod(
            "Lcom/reddit/account/usersettings/SwitchKt;",
            "renderLong",
            listOf("Z", "Z", "Z", "J").map { ImmutableMethodParameter(it, emptySet(), null) },
            "V",
            AccessFlags.PUBLIC.value,
            emptySet(),
            emptySet(),
            emptyImpl
        )
        assertNull(PatchSafety.findLockSwitchTriplet(nonMatchingMethod))
    }

    @Test
    fun findUnitFieldRef_resolvesLastUnitFieldOrReturnsNull() {
        val impl = MutableMethodImplementation(2).apply {
            addInstruction(
                BuilderInstruction21c(
                    Opcode.SGET_OBJECT, 0,
                    ImmutableFieldReference("Lkotlin/Unit;", "INSTANCE", "Lkotlin/Unit;")
                )
            )
            addInstruction(
                BuilderInstruction21c(
                    Opcode.SGET_OBJECT, 1,
                    ImmutableFieldReference("Lkotlin/Unit;", "a", "Lkotlin/Unit;")
                )
            )
        }
        val method = ImmutableMethod(
            "Lcom/reddit/account/usersettings/Coroutine;",
            "invokeSuspend",
            listOf(ImmutableMethodParameter("Ljava/lang/Object;", emptySet(), null)),
            "Ljava/lang/Object;",
            AccessFlags.PUBLIC.value,
            emptySet(),
            emptySet(),
            impl
        )
        assertEquals("Lkotlin/Unit;->a:Lkotlin/Unit;", PatchSafety.findUnitFieldRef(method))

        val noUnitImpl = MutableMethodImplementation(1).apply {
            addInstruction(BuilderInstruction11n(Opcode.CONST_4, 0, 0))
        }
        val noUnitMethod = ImmutableMethod(
            "Lcom/reddit/account/usersettings/Coroutine;",
            "invokeSuspend",
            listOf(ImmutableMethodParameter("Ljava/lang/Object;", emptySet(), null)),
            "Ljava/lang/Object;",
            AccessFlags.PUBLIC.value,
            emptySet(),
            emptySet(),
            noUnitImpl
        )
        assertNull(PatchSafety.findUnitFieldRef(noUnitMethod))
    }
}
