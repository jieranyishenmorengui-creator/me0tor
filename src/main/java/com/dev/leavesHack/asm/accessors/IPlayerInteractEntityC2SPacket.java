package com.dev.leavesHack.asm.accessors;

import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PlayerInteractEntityC2SPacket.class)
public interface IPlayerInteractEntityC2SPacket {
    // 1.21.1 字段名已改为 action，返回 Object 避开权限检查
    @Accessor("action")
    Object getActionHandler();
}
