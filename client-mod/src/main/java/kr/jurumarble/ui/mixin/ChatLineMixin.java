package kr.jurumarble.ui.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import kr.jurumarble.ui.ChatRows;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Both vanilla drawing and link hit-testing walk this same line visitor. */
@Mixin(targets="net.minecraft.client.gui.components.ChatComponent$1")
abstract class ChatLineMixin {
    @WrapOperation(method="accept",at=@At(value="INVOKE",target="Lnet/minecraft/client/multiplayer/chat/GuiMessage$Line;content()Lnet/minecraft/util/FormattedCharSequence;"))
    private FormattedCharSequence juru$colored(GuiMessage.Line line, Operation<FormattedCharSequence> original) {
        return ChatRows.focused() ? ChatRows.styled(line) : original.call(line);
    }
}
