package com.dev.leavesHack.asm.mixin;

import baritone.api.utils.BlockOptionalMetaLookup;
import baritone.pathing.movement.CalculationContext;
import baritone.process.MineProcess;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.List;

@Mixin(value = MineProcess.class, remap = false) // 如果 Baritone JAR 未被 Loom 重映射，保持 remap = false
public class MineProcessMixin {

    // 在 Baritone 源码中，这个 List<BlockPos> 叫 knownOreLocations
    @Shadow
    private List<BlockPos> knownOreLocations;

    // 如果你依然想在代码里用 'a' 这个变量名，可以这样写：
    @Shadow(aliases = {"knownOreLocations"})
    private List<BlockPos> a;
}
