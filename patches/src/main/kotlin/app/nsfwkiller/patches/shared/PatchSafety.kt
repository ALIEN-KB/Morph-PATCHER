package app.nsfwkiller.patches.shared

import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

/**
 * Shared bytecode inspection helpers that keep NSFW Killer hooks resilient when stacked
 * alongside other third-party Morphe patch bundles or across nearby app versions.
 */
object PatchSafety {
    private val LIST_ADD_OWNER_CLASSES = setOf(
        "Ljava/util/List;",
        "Ljava/util/MutableList;",
        "Ljava/util/Collection;",
        "Ljava/util/AbstractList;",
        "Ljava/util/ArrayList;"
    )

    /**
     * Resolves the Kotlin `Unit` singleton field (`Lkotlin/Unit;->a` vs `INSTANCE`, or R8-renamed
     * equivalent) from the method's own bytecode so coroutine hooks stay safe across versions.
     */
    fun findUnitFieldRef(method: Method): String? {
        val insns = method.implementation?.instructions?.toList() ?: return null
        for (i in insns.indices.reversed()) {
            val insn = insns[i]
            if (insn.opcode == Opcode.SGET_OBJECT && insn is ReferenceInstruction) {
                val ref = insn.reference as? FieldReference ?: continue
                if (ref.definingClass == "Lkotlin/Unit;" && ref.type == "Lkotlin/Unit;") {
                    return "${ref.definingClass}->${ref.name}:${ref.type}"
                }
            }
        }
        return null
    }

    /**
     * Checks that [instruction] is specifically a Collection/List `add(Object)` interface call
     * so hiding a settings row never accidentally `nop`s an unrelated third-party hook.
     */
    fun isListAddCall(instruction: Instruction): Boolean {
        if (instruction.opcode != Opcode.INVOKE_INTERFACE) return false
        val ref = (instruction as? ReferenceInstruction)?.reference as? MethodReference ?: return false
        return ref.name == "add" &&
            ref.parameterTypes.size == 1 &&
            ref.parameterTypes[0].toString() == "Ljava/lang/Object;" &&
            ref.definingClass in LIST_ADD_OWNER_CLASSES
    }

    /**
     * Extracts the single target register from either a standard or `/range` invocation
     * so hooks remain safe even when third-party patches push local registers past `v15`.
     */
    fun extractSingleArgRegister(instruction: Instruction): Int? = when (instruction) {
        is FiveRegisterInstruction -> instruction.registerC
        is RegisterRangeInstruction -> instruction.startRegister
        else -> null
    }

    /**
     * Finds the exact `(p1=0, p2=1, p3=0)` triplet injected by `redditLockNsfwSettingsPatch`
     * instead of blindly overwriting hardcoded indices `0` and `2`.
     *
     * Returns `Pair(p1Index, p3Index)`, or `null` if the triplet is not found.
     */
    fun findLockSwitchTriplet(method: Method): Pair<Int, Int>? {
        val impl = method.implementation ?: return null
        val insns = impl.instructions.toList()
        val paramWords = method.parameters.sumOf { param ->
            when (param.type) {
                "J", "D" -> 2
                else -> 1
            }
        }
        val isStatic = (method.accessFlags and AccessFlags.STATIC.value) != 0
        // Instance method: p0=this, p1=first explicit param (registerCount - paramWords).
        // Static method:   p0=first explicit param, p1=second explicit param.
        val targetP1 = if (isStatic) impl.registerCount - paramWords + 1 else impl.registerCount - paramWords
        val targetP2 = targetP1 + 1
        val targetP3 = targetP1 + 2

        for (i in 0..(insns.size - 3)) {
            val a = insns[i]
            val b = insns[i + 1]
            val c = insns[i + 2]
            if (isConstZero(a, targetP1) && isConstOne(b, targetP2) && isConstZero(c, targetP3)) {
                return i to (i + 2)
            }
        }
        return null
    }

    private fun isConstZero(insn: Instruction, expectedReg: Int): Boolean =
        insn is OneRegisterInstruction &&
            insn is NarrowLiteralInstruction &&
            insn.registerA == expectedReg &&
            insn.narrowLiteral == 0

    private fun isConstOne(insn: Instruction, expectedReg: Int): Boolean =
        insn is OneRegisterInstruction &&
            insn is NarrowLiteralInstruction &&
            insn.registerA == expectedReg &&
            insn.narrowLiteral == 1
}
