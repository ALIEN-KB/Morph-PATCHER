package app.nsfwkiller.patches.shared

import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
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
}
