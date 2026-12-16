package com.example.aimassist.mixin;

import com.example.aimassist.ChatCoords;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChatHud.class)
public class ChatHudMixin {
    @ModifyVariable(method = "addMessage(Lnet/minecraft/text/Text;)V", at = @At("HEAD"), argsOnly = true)
    private Text aimassist$addCoords(Text message) {
        com.example.aimassist.Diag.chat = true;
        return ChatCoords.process(message);
    }
}
