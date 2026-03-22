package com.dev.leavesHack.modules;

import com.dev.leavesHack.LeavesHack;
import com.dev.leavesHack.asm.accessors.ILivingEntity;
import com.dev.leavesHack.utils.combat.CombatUtil;
import com.dev.leavesHack.utils.entity.InventoryUtil;
import com.dev.leavesHack.utils.math.Timer;
import com.dev.leavesHack.utils.rotation.Rotation;
import meteordevelopment.meteorclient.events.packets.PacketEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.FindItemResult;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.Tameable;
import net.minecraft.entity.mob.EndermanEntity;
import net.minecraft.entity.mob.ZombifiedPiglinEntity;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.item.*;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

import java.util.Set;
import java.util.function.Predicate;

import static com.dev.leavesHack.utils.world.BlockUtil.getClosestPointToBox;
import com.dev.leavesHack.asm.accessors.IPlayerInteractEntityC2SPacket;
public class Aura extends Module {
    public static Aura INSTANCE;

    public Aura() {
        super(LeavesHack.CATEGORY, "Aura", "Advanced KillAura for anti-cheat testing.");
        INSTANCE = this;
    }

    private final SettingGroup sgGeneral = this.settings.getDefaultGroup();

    private final Setting<Integer> targetRange = sgGeneral.add(new IntSetting.Builder()
        .name("TargetRange")
        .defaultValue(6)
        .min(0)
        .sliderMax(8)
        .build()
    );

    public final Setting<Double> attackRange = sgGeneral.add(new DoubleSetting.Builder()
        .name("Range")
        .defaultValue(3.5)
        .min(0)
        .sliderMax(8)
        .build()
    );

    private final Setting<Weapon> weapon = sgGeneral.add(new EnumSetting.Builder<Weapon>()
        .name("Weapon")
        .description("Only attacks an entity when a specified weapon is in your hand.")
        .defaultValue(Weapon.Sword)
        .build()
    );

    private final Setting<Boolean> autoSwitch = sgGeneral.add(new BoolSetting.Builder()
        .name("AutoSwitch")
        .description("Switches to your selected weapon when attacking the target.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Boolean> reset = sgGeneral.add(new BoolSetting.Builder()
        .name("Reset")
        .description("Resets the attack timer when a swing or interact packet is sent.")
        .defaultValue(true)
        .build()
    );

    public final Setting<Integer> hurtTime = sgGeneral.add(new IntSetting.Builder()
        .name("HurtTime")
        .defaultValue(10)
        .min(0)
        .sliderMax(10)
        .build()
    );

    public final Setting<Double> cooldown = sgGeneral.add(new DoubleSetting.Builder()
        .name("Cooldown")
        .defaultValue(0.55)
        .min(0)
        .sliderMax(1)
        .build()
    );

    public final Setting<Double> wallRange = sgGeneral.add(new DoubleSetting.Builder()
        .name("WallRange")
        .defaultValue(3.5)
        .min(0.1)
        .sliderMax(7)
        .build()
    );

    private final Setting<Boolean> usingPause = sgGeneral.add(new BoolSetting.Builder()
        .name("UsingPause")
        .defaultValue(true)
        .build()
    );

    private final Setting<Set<EntityType<?>>> entities = sgGeneral.add(new EntityTypeListSetting.Builder()
        .name("entities")
        .description("Entities to attack.")
        .onlyAttackable()
        .defaultValue(EntityType.PLAYER)
        .build()
    );

    private final Setting<Boolean> rotate = sgGeneral.add(new BoolSetting.Builder()
        .name("Rotate")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> ignoreNamed = sgGeneral.add(new BoolSetting.Builder()
        .name("ignore-named")
        .description("Whether or not to attack mobs with a name.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> ignorePassive = sgGeneral.add(new BoolSetting.Builder()
        .name("ignore-passive")
        .description("Will only attack sometimes passive mobs if they are targeting you.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Boolean> ignoreTamed = sgGeneral.add(new BoolSetting.Builder()
        .name("ignore-tamed")
        .description("Will avoid attacking mobs you tamed.")
        .defaultValue(true)
        .build()
    );

    private final Timer tick = new Timer();
    public static Entity target;
    public boolean swapped;
    public static int previousSlot;

    @Override
    public void onActivate() {
        tick.setMs(9999999);
    }

    @Override
    public String getInfoString() {
        return target == null ? null : target.getName().getString();
    }


    @EventHandler
    public void onPacket(PacketEvent.Send event) {
        if (reset.get()) {
            Packet<?> packet = event.packet;

            // 1. 检查是否为交互包
            if (packet instanceof PlayerInteractEntityC2SPacket interactPacket) {
                try {
                    // --- 暴力反射开始 ---
                    // 在 1.21.1 中，该字段的混淆名通常是 field_12871
                    // 我们通过“遍历字段类型”来精准定位，不依赖任何名字（action/type/field_xxx）
                    java.lang.reflect.Field actionField = null;
                    for (java.lang.reflect.Field f : interactPacket.getClass().getDeclaredFields()) {
                        // 寻找类型名包含 "Handler" 的私有字段
                        if (f.getType().getName().contains("InteractTypeHandler")) {
                            actionField = f;
                            break;
                        }
                    }

                    if (actionField != null) {
                        actionField.setAccessible(true);
                        Object handler = actionField.get(interactPacket);

                        if (handler != null) {
                            // 2. 拿到 Handler 后，反射调用 getType() 方法
                            java.lang.reflect.Method getTypeMethod = handler.getClass().getDeclaredMethod("getType");
                            getTypeMethod.setAccessible(true);
                            Object typeEnum = getTypeMethod.invoke(handler);

                            // 3. 关键绕过：直接对比字符串 "ATTACK"
                            // 这样你的代码里就永远不会出现报错的 "InteractType" 类名
                            if (typeEnum != null && typeEnum.toString().equals("ATTACK")) {
                                tick.reset();
                            }
                        }
                    }
                } catch (Exception e) {
                    // 如果反射失败（比如版本大改），在这里静默或者打个日志
                    // LeavesHack.LOG.error("Aura Reflection Error", e);
                }
            }

            // 挥手包逻辑（通常是 public，没问题）
            if (packet instanceof HandSwingC2SPacket) {
                tick.reset();
            }
        }
    }

    @EventHandler
    public void onTick(TickEvent.Pre event) {
        if (mc.player == null || mc.world == null) return;

        target = getTarget(targetRange.get());
        if (target == null) return;

        doAura();
    }

    private void doAura() {
        if (!check()) return;

        if (autoSwitch.get() && !itemInHand()) {
            Predicate<ItemStack> predicate = switch (weapon.get()) {
                case Axe -> stack -> stack.getItem() instanceof AxeItem;
                case Sword -> stack -> stack.getItem() instanceof SwordItem;
                case Mace -> stack -> stack.getItem() instanceof MaceItem;
                case Trident -> stack -> stack.getItem() instanceof TridentItem;
                case All -> stack -> stack.getItem() instanceof AxeItem || stack.getItem() instanceof SwordItem || stack.getItem() instanceof MaceItem || stack.getItem() instanceof TridentItem;
                default -> o -> true;
            };

            FindItemResult weaponResult = InvUtils.findInHotbar(predicate);
            if (!swapped) {
                previousSlot = mc.player.getInventory().selectedSlot;
                swapped = true;
            }
            if (weaponResult.found()) {
                InventoryUtil.switchToSlot(weaponResult.slot());
            }
        }

        if (!itemInHand()) return;

        if (rotate.get()) {
            Vec3d hitVec = getAttackVec(target);
            Rotation.snapAt(hitVec);
        }

        // 发送攻击包
        mc.getNetworkHandler().sendPacket(PlayerInteractEntityC2SPacket.attack(target, mc.player.isSneaking()));

        // 客户端逻辑同步
        mc.player.resetLastAttackedTicks();
        mc.player.swingHand(Hand.MAIN_HAND);
        tick.reset();

        if (rotate.get()) {
            Rotation.snapBack();
        }
    }

    private boolean itemInHand() {
        ItemStack stack = mc.player.getMainHandStack();
        return switch (weapon.get()) {
            case Axe -> stack.getItem() instanceof AxeItem;
            case Sword -> stack.getItem() instanceof SwordItem;
            case Mace -> stack.getItem() instanceof MaceItem;
            case Trident -> stack.getItem() instanceof TridentItem;
            case All -> stack.getItem() instanceof AxeItem || stack.getItem() instanceof SwordItem || stack.getItem() instanceof MaceItem || stack.getItem() instanceof TridentItem;
            default -> true;
        };
    }

    private boolean check() {
        if (!tick.passedMs(cooldown.get() * 1000)) return false;
        if (target instanceof LivingEntity entity && entity.hurtTime > hurtTime.get()) return false;
        return usingPause.get() || !mc.player.isUsingItem();
    }

    private Entity getTarget(double range) {
        Entity target = null;
        double distance = range;

        for (Entity entity : mc.world.getEntities()) {
            if (entity == mc.player || !entity.isAlive()) continue;
            if (!entities.get().contains(entity.getType())) continue;
            if (ignoreNamed.get() && entity.hasCustomName()) continue;

            if (ignoreTamed.get() && entity instanceof Tameable tameable) {
                if (tameable.getOwnerUuid() != null && tameable.getOwnerUuid().equals(mc.player.getUuid())) continue;
            }

            if (ignorePassive.get()) {
                if (entity instanceof EndermanEntity enderman && !enderman.isAngry()) continue;
                if (entity instanceof ZombifiedPiglinEntity piglin && !piglin.isAttacking()) continue;
                if (entity instanceof WolfEntity wolf && !wolf.isAttacking()) continue;
            }

            double dist = mc.player.distanceTo(entity);
            if (dist > range) continue;
            if (!mc.player.canSee(entity) && dist > wallRange.get()) continue;
            if (!CombatUtil.isValid(entity, attackRange.get())) continue;

            if (target == null || dist < distance) {
                target = entity;
                distance = dist;
            }
        }
        return target;
    }

    private Vec3d getAttackVec(Entity entity) {
        return getClosestPointToBox(mc.player.getEyePos(), entity.getBoundingBox());
    }

    public enum Weapon {
        Sword, Axe, Mace, Trident, All, Any
    }
}
