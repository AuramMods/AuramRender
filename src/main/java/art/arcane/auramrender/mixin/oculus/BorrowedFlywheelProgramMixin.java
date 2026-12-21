package art.arcane.auramrender.mixin.oculus;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "top.leonx.irisflw.flywheel.IrisFlwCompatGlProgram", remap = false)
abstract class BorrowedFlywheelProgramMixin {
    protected void deleteInternal(int handle) {
    }
}
