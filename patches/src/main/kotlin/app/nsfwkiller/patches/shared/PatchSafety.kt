package app.nsfwkiller.patches.shared

import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

/**
 * Shared bytecode inspection helpers that keep NSFW Killer hooks resilient when stacked
 * alongside third-party Morphe patch bundles (e.g. Piko) or across nearby app versions.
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
     * Returns true if [method] already invokes any of [methodNames] on [classDescriptor]
     * (used to enforce deterministic mode precedence regardless of patch execution order).
     */
    fun hasInvokeTo(method: Method, classDescriptor: String, methodNames: Set<String>): Boolean {
        val insns = method.implementation?.instructions ?: return false
        return insns.any { insn ->
            insn is ReferenceInstruction &&
                (insn.reference as? MethodReference)?.let { ref ->
                    ref.definingClass == classDescriptor && ref.name in methodNames
                } == true
        }
    }

    /**
     * Returns true if [method] already starts with a direct Reddit text-only return
     * injected by [redditTextOnlyModePatch].
     */
    fun hasRedditDirectTextOnlyReturn(method: Method): Boolean {
        val insns = method.implementation?.instructions?.take(4)?.toList() ?: return false
        if (insns.size < 2) return false
        val first = insns[0]
        val second = insns[1]
        if (first.opcode == Opcode.CONST_4 &&
            first is NarrowLiteralInstruction &&
            first.narrowLiteral == 0 &&
            (second.opcode == Opcode.RETURN || second.opcode == Opcode.RETURN_OBJECT)
        ) {
            return true
        }
        return first is ReferenceInstruction &&
            (first.reference as? MethodReference)?.let {
                it.definingClass == "Lkotlin/collections/MapsKt;" && it.name == "emptyMap"
            } == true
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
        val isStatic = (method.accessFlags and com.android.tools.smali.dexlib2.AccessFlags.STATIC.value) != 0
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
