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

import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class BobChicken implements ModInitializer {
    public static final String MOD_ID = "bobchicken";
    public static final String BOB_TAG = "is_bob_the_chicken";
    public static final String BUFF_TAG = "is_buff_bob";
    public static final int GROW_UP_TICKS = 1728000;
    private static int itemTimer = 0;
    private static int aiTimer = 0;
    private static final Random RANDOM = new Random();
    private static final Map<UUID, ServerBossEvent> BOB_BOSS_BARS = new HashMap<>();

    public static final Item MEDIUM_HEALTH_POTION = registerItem("medium_health_potion");
    public static final Item MEGA_HEALTH_POTION = registerItem("mega_health_potion");

    private static final List<Item> HELPFUL_ITEMS = List.of(
        Items.NETHERITE_BLOCK, Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE,
        Items.DIAMOND_SWORD, Items.SHIELD, Items.TOTEM_OF_UNDYING,
        Items.OBSIDIAN, Items.COBWEB, Items.ARROW, Items.BOW, Items.IRON_GOLEM_SPAWN_EGG
    );

    private static Item registerItem(String name) {
        Identifier id = Identifier.fromNamespaceAndPath(MOD_ID, name);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key).stacksTo(16)));
    }

        private static ServerBossEvent getOrCreateBossBar(UUID bobId) {
        return BOB_BOSS_BARS.computeIfAbsent(bobId, id ->
            new ServerBossEvent(
                Identifier.fromNamespaceAndPath(MOD_ID, "bob_" + id),
                Component.literal("Bob [100/100 HP]"),
                BossEvent.BossBarColor.YELLOW,
                BossEvent.BossBarOverlay.PROGRESS
            )
        );
    }


    private static void transformToBuffBob(ServerLevel level, Chicken bob) {
        if (bob.entityTags().contains(BUFF_TAG)) return;
        bob.addTag(BUFF_TAG);
        bob.setBaby(false);
        if (bob.getAttribute(Attributes.SCALE) != null) bob.getAttribute(Attributes.SCALE).setBaseValue(2.5);
        if (bob.getAttribute(Attributes.MAX_HEALTH) != null) bob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(300.0);
        if (bob.getAttribute(Attributes.MOVEMENT_SPEED) != null) bob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.35);
        bob.setHealth(300.0f);
        bob.setCustomName(Component.literal("Bob").withStyle(Style.EMPTY.withColor(0xFF5555).withBold(true)));

        level.playSound(null, bob.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 1.5f, 0.8f);
        for (ServerPlayer p : level.players()) {
            p.sendSystemMessage(Component.literal("Bob has grown up!").withStyle(Style.EMPTY.withColor(0xAA0000).withBold(true)), false);
        }
    }

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(Commands.literal("spawnbob")
                .executes(context -> {
                    ServerLevel level = context.getSource().getLevel();
                    EntityType<?> chickenType = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("chicken"));
                    if (!(chickenType.create(level, EntitySpawnReason.COMMAND) instanceof Chicken bob)) return 0;

                    bob.snapTo(context.getSource().getPosition().x, context.getSource().getPosition().y, context.getSource().getPosition().z, 0, 0);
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
                    context.getSource().sendSuccess(() -> Component.literal("Bob spawned!").withStyle(Style.EMPTY.withColor(0x55FF55)), true);
                    return 1;
                }));

            dispatcher.register(Commands.literal("growbob")
                .executes(context -> {
                    ServerLevel level = context.getSource().getLevel();
                    Vec3 pos = context.getSource().getPosition();
                    AABB box = new AABB(pos.x - 64, pos.y - 64, pos.z - 64, pos.x + 64, pos.y + 64, pos.z + 64);
                    List<Chicken> bobs = level.getEntitiesOfClass(Chicken.class, box, b -> b.entityTags().contains(BOB_TAG) && !b.entityTags().contains(BUFF_TAG));
                    if (bobs.isEmpty()) {
                        context.getSource().sendFailure(Component.literal("No Bob found within 64 blocks!"));
                        return 0;
                    }
                    for (Chicken bob : bobs) {
                        transformToBuffBob(level, bob);
                    }
                    return bobs.size();
                }));
        });

        UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (!level.isClientSide() && entity instanceof Chicken bob && bob.entityTags().contains(BOB_TAG)) {
                getOrCreateBossBar(bob.getUUID());
                ItemStack stack = player.getItemInHand(hand);
                if (stack.is(MEGA_HEALTH_POTION) && bob.getHealth() < bob.getMaxHealth()) {
                    bob.setHealth(Math.min(bob.getMaxHealth(), bob.getHealth() + 50.0f));
                    stack.consume(1, player);
                    level.playSound(null, bob.blockPosition(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 1.0f, 1.2f);
                    if (player instanceof ServerPlayer serverPlayer) {
                        serverPlayer.sendSystemMessage(Component.literal("Healed Bob! HP: " + (int)bob.getHealth() + "/" + (int)bob.getMaxHealth()).withStyle(Style.EMPTY.withColor(0xFF55FF)), true);
                    }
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
                        ItemStack reward = new ItemStack(chosen, chosen == Items.NETHERITE_BLOCK ? 2 : 1);
                        player.getInventory().add(reward);
                        player.sendSystemMessage(Component.literal("Supply Drop! Received: " + reward.getItem().getName(reward).getString()).withStyle(Style.EMPTY.withColor(0x55FFFF)), true);
                    }
                }
            }

            aiTimer++;
            if (aiTimer < 10) return;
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

    private static void handleBobLogic(ServerLevel level, Chicken bob, ServerBossEvent bossBar) {
        boolean isBuff = bob.entityTags().contains(BUFF_TAG);
        String label = "Bob [" + (int)Math.ceil(bob.getHealth()) + "/" + (int)bob.getMaxHealth() + " HP]";
        bossBar.setName(Component.literal(label).withStyle(Style.EMPTY.withColor(isBuff ? 0xFF5555 : 0xFFAA00).withBold(true)));
        bossBar.setProgress(Math.max(0.0f, Math.min(1.0f, bob.getHealth() / bob.getMaxHealth())));
        bossBar.setColor(isBuff ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.YELLOW);
        bossBar.setOverlay(isBuff ? BossEvent.BossBarOverlay.NOTCHED_10 : BossEvent.BossBarOverlay.PROGRESS);

        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(bob) <= 4096.0) {
                bossBar.addPlayer(player);
            } else {
                bossBar.removePlayer(player);
            }
        }

        AABB searchBox = bob.getBoundingBox().inflate(16.0);
        List<Mob> nearbyMobs = level.getEntitiesOfClass(Mob.class, searchBox, mob -> mob != bob && mob.isAlive());
        for (Mob mob : nearbyMobs) {
            if (mob.getTarget() != bob) mob.setTarget(bob);
            if (mob.distanceToSqr(bob) > 2.25) mob.getNavigation().moveTo(bob, 1.25);
        }

        if (!isBuff) {
            bob.setBaby(true);
            Player nearest = level.getNearestPlayer(bob, 32.0);
            if (nearest != null && bob.distanceToSqr(nearest) > 9.0) bob.getNavigation().moveTo(nearest, 1.35);
        } else {
            Mob closestMob = nearbyMobs.stream().min(Comparator.comparingDouble(m -> m.distanceToSqr(bob))).orElse(null);
            if (closestMob != null) {
                bob.getNavigation().moveTo(closestMob, 1.5);
                if (bob.distanceToSqr(closestMob) <= 12.25) {
                    closestMob.hurtServer(level, level.damageSources().mobAttack(bob), 18.0f);
                }
            } else {
                Player nearest = level.getNearestPlayer(bob, 32.0);
                if (nearest != null && bob.distanceToSqr(nearest) > 16.0) bob.getNavigation().moveTo(nearest, 1.35);
            }
        }

        if (bob.tickCount >= GROW_UP_TICKS && !isBuff) {
            transformToBuffBob(level, bob);
        }
    }
}

