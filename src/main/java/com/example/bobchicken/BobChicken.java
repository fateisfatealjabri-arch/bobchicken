package com.example.bobchicken;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.*;

public class BobChicken implements ModInitializer {
    public static final String MOD_ID = "bobchicken";
    public static final String BOB_TAG = "is_bob_the_chicken";
    public static final String BUFF_TAG = "is_buff_bob";
    public static final int GROW_UP_TICKS = 1728000;
    private static int itemTimer = 0;
    private static int aiTimer = 0;
    private static final Random RANDOM = new Random();
    private static final Map< UUID, ServerBossEvent > BOB_BOSS_BARS = new HashMap< >();

    public static final Item MEDIUM_HEALTH_POTION = registerItem("medium_health_potion");
    public static final Item MEGA_HEALTH_POTION = registerItem("mega_health_potion");

    private static final List< Item > HELPFUL_ITEMS = List.of(
        Items.NETHERITE_BLOCK, Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE,
        Items.BREEZE_ROD, Items.MACE, Items.DIAMOND_SWORD, Items.SHIELD,
        Items.TOTEM_OF_UNDYING, Items.OBSIDIAN, Items.COBWEB, Items.ARROW, Items.BOW,
        Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS,
        Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS,
        Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS
    );

    private static final Set< Item > RARE_STACKABLES = Set.of(
        Items.NETHERITE_BLOCK, Items.ENCHANTED_GOLDEN_APPLE, Items.BREEZE_ROD
    );

    private static Item registerItem(String name) {
        Identifier id = Identifier.fromNamespaceAndPath(MOD_ID, name);
        ResourceKey< Item > key = ResourceKey.create(Registries.ITEM, id);
        return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key).stacksTo(16)));
    }

    private static ServerBossEvent getOrCreateBossBar(UUID bobId) {
        return BOB_BOSS_BARS.computeIfAbsent(bobId, id ->
            new ServerBossEvent(id, Component.literal("Bob [100/100 HP]"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS)
        );
    }

    private static void transformToBuffBob(ServerLevel level, Chicken bob) {
        if (bob.entityTags().contains(BUFF_TAG)) return;
        bob.addTag(BUFF_TAG);
        bob.setBaby(false);
        if (bob.getAttribute(Attributes.SCALE) != null) bob.getAttribute(Attributes.SCALE).setBaseValue(2.5);
        if (bob.getAttribute(Attributes.MAX_HEALTH) != null) bob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(600.0);
        if (bob.getAttribute(Attributes.MOVEMENT_SPEED) != null) bob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.35);
        bob.setHealth(600.0f);
        bob.setCustomName(Component.literal("Bob").withStyle(Style.EMPTY.withColor(0xFF5555).withBold(true)));
        level.playSound(null, bob.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 1.5f, 0.8f);
        for (ServerPlayer p : level.players()) {
            p.sendSystemMessage(Component.literal("Bob has grown up! Right-click him to ride and fly!").withStyle(Style.EMPTY.withColor(0xAA0000).withBold(true)), false);
        }
    }

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(Commands.literal("spawnbob").executes(ctx -> {
                ServerLevel level = ctx.getSource().getLevel();
                EntityType< ? > type = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("chicken"));
                if (!(type.create(level, EntitySpawnReason.COMMAND) instanceof Chicken bob)) return 0;
                bob.snapTo(ctx.getSource().getPosition().x, ctx.getSource().getPosition().y, ctx.getSource().getPosition().z, 0, 0);
                bob.setBaby(true);
                bob.setAge(-GROW_UP_TICKS);
                bob.addTag(BOB_TAG);
                bob.setCustomName(Component.literal("Bob").withStyle(Style.EMPTY.withColor(0xFFAA00).withBold(true)));
                bob.setCustomNameVisible(true);
                bob.setGlowingTag(true);
                bob.setPersistenceRequired();
                if (bob.getAttribute(Attributes.MAX_HEALTH) != null) bob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
                bob.setHealth(100.0f);
                level.addFreshEntity(bob);
                getOrCreateBossBar(bob.getUUID());
                ctx.getSource().sendSuccess(() -> Component.literal("Bob spawned!").withStyle(Style.EMPTY.withColor(0x55FF55)), true);
                return 1;
            }));

            dispatcher.register(Commands.literal("growbob").executes(ctx -> {
                ServerLevel level = ctx.getSource().getLevel();
                Vec3 pos = ctx.getSource().getPosition();
                AABB box = new AABB(pos.x - 64, pos.y - 64, pos.z - 64, pos.x + 64, pos.y + 64, pos.z + 64);
                List< Chicken > bobs = level.getEntitiesOfClass(Chicken.class, box, b -> b.entityTags().contains(BOB_TAG) && !b.entityTags().contains(BUFF_TAG));
                if (bobs.isEmpty()) {
                    ctx.getSource().sendFailure(Component.literal("No Bob found within 64 blocks!"));
                    return 0;
                }
                for (Chicken bob : bobs) transformToBuffBob(level, bob);
                return bobs.size();
            }));
        });

               UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (!level.isClientSide() && hand == InteractionHand.MAIN_HAND && entity instanceof Chicken bob && bob.entityTags().contains(BOB_TAG)) {
                getOrCreateBossBar(bob.getUUID());
                ItemStack stack = player.getItemInHand(hand);
                float healAmount = stack.is(MEGA_HEALTH_POTION) ? 600.0f : (stack.is(MEDIUM_HEALTH_POTION) ? 300.0f : 0.0f);
                if (healAmount > 0.0f) {
                    if (bob.getMaxHealth() > bob.getHealth()) {
                        bob.setHealth(Math.min(bob.getMaxHealth(), bob.getHealth() + healAmount));
                        stack.consume(1, player);
                        level.playSound(null, bob.blockPosition(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 1.0f, 1.2f);
                        if (player instanceof ServerPlayer serverPlayer) {
                            serverPlayer.sendSystemMessage(Component.literal("Healed Bob! HP: " + (int)bob.getHealth() + "/" + (int)bob.getMaxHealth()).withStyle(Style.EMPTY.withColor(0xFF55FF)), true);
                        }
                        return InteractionResult.SUCCESS;
                    }
                    return InteractionResult.PASS;
                }
                if (bob.entityTags().contains(BUFF_TAG) && !bob.isVehicle()) {
                    player.startRiding(bob);
                    return InteractionResult.SUCCESS;
                }
            }
            return InteractionResult.PASS;
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            itemTimer++;
            if (itemTimer >= 1200) {
                itemTimer = 0;
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    int roll = RANDOM.nextInt(HELPFUL_ITEMS.size() + 2);
                    if (roll == HELPFUL_ITEMS.size()) {
                        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "execute as " + player.getName().getString() + " run orbital give nuke");
                        player.sendSystemMessage(Component.literal("Supply Drop! Received: Orbital Nuke").withStyle(Style.EMPTY.withColor(0xFF5555)), true);
                    } else if (roll == HELPFUL_ITEMS.size() + 1) {
                        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "execute as " + player.getName().getString() + " run orbital give stab");
                        player.sendSystemMessage(Component.literal("Supply Drop! Received: Orbital Stab").withStyle(Style.EMPTY.withColor(0x55FFFF)), true);
                    } else {
                        Item chosen = HELPFUL_ITEMS.get(roll);
                        int maxStack = chosen.getDefaultMaxStackSize();
                        int count = 1;
                        if (maxStack > 1) {
                            int tierRoll = RANDOM.nextInt(100);
                            if (RARE_STACKABLES.contains(chosen)) {
                                if (50 > tierRoll) count = 1 + RANDOM.nextInt(5);
                                else if (75 > tierRoll) count = 6 + RANDOM.nextInt(5);
                                else if (95 > tierRoll) count = 11 + RANDOM.nextInt(10);
                                else count = 21 + RANDOM.nextInt(maxStack - 20);
                            } else {
                                if (85 > tierRoll) count = 1 + RANDOM.nextInt(Math.min(20, maxStack));
                                else count = 21 + RANDOM.nextInt(maxStack - 20);
                            }
                        }
                        ItemStack reward = new ItemStack(chosen, count);
                        player.getInventory().add(reward);
                        player.sendSystemMessage(Component.literal("Supply Drop! Received: " + count + "x " + reward.getItem().getName(reward).getString()).withStyle(Style.EMPTY.withColor(0x55FFFF)), true);
                    }
                }
            }

            for (ServerLevel level : server.getAllLevels()) {
                for (UUID id : BOB_BOSS_BARS.keySet()) {
                    if (level.getEntity(id) instanceof Chicken bob && bob.isAlive()) handleFlight(bob);
                }
            }

            aiTimer++;
            if (10 > aiTimer) return;
            aiTimer = 0;

            for (ServerLevel level : server.getAllLevels()) {
                for (ServerPlayer player : level.players()) {
                    for (Chicken bob : level.getEntitiesOfClass(Chicken.class, player.getBoundingBox().inflate(64.0), b -> b.entityTags().contains(BOB_TAG))) {
                        getOrCreateBossBar(bob.getUUID());
                    }
                }
                Iterator<Map.Entry<UUID, ServerBossEvent>> it = BOB_BOSS_BARS.entrySet().iterator();
                while (it.hasNext()) {
                    Map.Entry<UUID, ServerBossEvent> entry = it.next();
                    ServerBossEvent bossBar = entry.getValue();
                    if (level.getEntity(entry.getKey()) instanceof Chicken bob) {
                        if (!bob.isAlive()) {
                            bossBar.removeAllPlayers();
                            it.remove();
                        } else {
                            handleBobLogic(level, bob, bossBar);
                        }
                    }
                }
            }
        });
    }

    private static void handleFlight(Chicken bob) {
        if (bob.getFirstPassenger() instanceof ServerPlayer rider) {
            bob.setNoGravity(true);
            bob.resetFallDistance();
            rider.resetFallDistance();
            bob.setYRot(rider.getYRot());
            bob.setYHeadRot(rider.getYRot());
            if (rider.zza > 0.0f) bob.setDeltaMovement(rider.getLookAngle().scale(0.85));
            else if (0.0f > rider.zza) bob.setDeltaMovement(rider.getLookAngle().scale(-0.45));
            else bob.setDeltaMovement(Vec3.ZERO);
            bob.hurtMarked = true;
        } else if (bob.isNoGravity()) {
            bob.setNoGravity(false);
        }
    }

    private static void handleBobLogic(ServerLevel level, Chicken bob, ServerBossEvent bossBar) {
        boolean isBuff = bob.entityTags().contains(BUFF_TAG);
        bossBar.setName(Component.literal("Bob [" + (int)Math.ceil(bob.getHealth()) + "/" + (int)bob.getMaxHealth() + " HP]").withStyle(Style.EMPTY.withColor(isBuff ? 0xFF5555 : 0xFFAA00).withBold(true)));
        bossBar.setProgress(Math.max(0.0f, Math.min(1.0f, bob.getHealth() / bob.getMaxHealth())));
        bossBar.setColor(isBuff ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.YELLOW);
        bossBar.setOverlay(isBuff ? BossEvent.BossBarOverlay.NOTCHED_10 : BossEvent.BossBarOverlay.PROGRESS);

        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(bob) <= 4096.0) bossBar.addPlayer(player);
            else bossBar.removePlayer(player);
        }

        AABB searchBox = bob.getBoundingBox().inflate(16.0);
        List<Mob> nearbyMobs = level.getEntitiesOfClass(Mob.class, searchBox, mob -> mob != bob && mob.isAlive());
        for (Mob mob : nearbyMobs) {
            if (mob.getTarget() != bob) mob.setTarget(bob);
            if (mob.distanceToSqr(bob) > 2.25) mob.getNavigation().moveTo(bob, 1.25);
        }

        if (bob.isVehicle()) return;

        if (!isBuff) {
            bob.setBaby(true);
            Player nearest = level.getNearestPlayer(bob, 32.0);
            if (nearest != null && bob.distanceToSqr(nearest) > 9.0) bob.getNavigation().moveTo(nearest, 1.35);
        } else {
            Mob closestMob = nearbyMobs.stream().min(Comparator.comparingDouble(m -> m.distanceToSqr(bob))).orElse(null);
            if (closestMob != null) {
                bob.getNavigation().moveTo(closestMob, 1.5);
                if (bob.distanceToSqr(closestMob) <= 12.25) closestMob.hurtServer(level, level.damageSources().mobAttack(bob), 18.0f);
            } else {
                Player nearest = level.getNearestPlayer(bob, 32.0);
                if (nearest != null && bob.distanceToSqr(nearest) > 16.0) bob.getNavigation().moveTo(nearest, 1.35);
            }
        }

        if (bob.tickCount >= GROW_UP_TICKS && !isBuff) transformToBuffBob(level, bob);
    }
}
