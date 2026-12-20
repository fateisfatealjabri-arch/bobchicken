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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

import java.util.Comparator;
import java.util.List;
import java.util.Random;

public class BobChicken implements ModInitializer {
    public static final String MOD_ID = "bobchicken";
    public static final String BOB_TAG = "is_bob_the_chicken";
    public static final String BUFF_TAG = "is_buff_bob";

    public static final int GROW_UP_TICKS = 1728000; // 24 real hours
    private static int itemTimer = 0;
    private static final Random RANDOM = new Random();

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

    @Override
    public void onInitialize() {
        // 1. Command to spawn Baby Bob: /spawnbob
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(Commands.literal("spawnbob")
                .requires(Commands.hasPermission(Commands.LEVEL_MODERATORS))
                .executes(context -> {
                    ServerLevel level = context.getSource().getLevel();
                    Chicken bob = new Chicken(EntityType.CHICKEN, level);
                    bob.snapTo(
                        context.getSource().getPosition().x,
                        context.getSource().getPosition().y,
                        context.getSource().getPosition().z,
                        0, 0
                    );
                    bob.setBaby(true);
                    bob.setAge(-GROW_UP_TICKS);
                    bob.addTag(BOB_TAG);
                    bob.setCustomName(Component.literal("Baby Bob [100/100 HP]")
                        .withStyle(Style.EMPTY.withColor(0xFFAA00).withBold(true)));
                    bob.setCustomNameVisible(true);
                    bob.setGlowingTag(true);
                    bob.setPersistenceRequired();

                    if (bob.getAttribute(Attributes.MAX_HEALTH) != null) {
                        bob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
                    }
                    bob.setHealth(100.0f);

                    level.addFreshEntity(bob);
                    context.getSource().sendSuccess(() -> Component.literal("Baby Bob spawned! Keep him safe for 24 hours!")
                        .withStyle(Style.EMPTY.withColor(0x55FF55)), true);
                    return 1;
                }));
        });

        // 2. Right-click Bob with Mega Health Potion to heal him
        UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (!level.isClientSide() && entity instanceof Chicken bob && bob.getTags().contains(BOB_TAG)) {
                ItemStack stack = player.getItemInHand(hand);
                if (stack.is(MEGA_HEALTH_POTION) && bob.getHealth() < bob.getMaxHealth()) {
                    bob.setHealth(Math.min(bob.getMaxHealth(), bob.getHealth() + 50.0f));
                    if (!player.isCreative()) stack.shrink(1);
                    level.playSound(null, bob.blockPosition(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 1.0f, 1.2f);
                    if (player instanceof ServerPlayer serverPlayer) {
                        serverPlayer.sendSystemMessage(Component.literal("Healed Bob! HP: " + (int)bob.getHealth() + "/" + (int)bob.getMaxHealth())
                            .withStyle(Style.EMPTY.withColor(0xFF55FF)), true);
                    }
                    return InteractionResult.SUCCESS;
                }
            }
            return InteractionResult.PASS;
        });

        // 3. Every Minute Item Drop (includes /orbital give nuke & /orbital give stab)
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            itemTimer++;
            if (itemTimer >= 1200) { // 60 seconds
                itemTimer = 0;
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    int roll = RANDOM.nextInt(HELPFUL_ITEMS.size() + 2);
                    if (roll == HELPFUL_ITEMS.size()) {
                        server.getCommands().performPrefixedCommand(
                            server.createCommandSourceStack().withSuppressedOutput(),
                            "execute as " + player.getName().getString() + " run orbital give nuke"
                        );
                        player.sendSystemMessage(Component.literal("Supply Drop! Received: Orbital Nuke")
                            .withStyle(Style.EMPTY.withColor(0xFF5555)), true);
                    } else if (roll == HELPFUL_ITEMS.size() + 1) {
                        server.getCommands().performPrefixedCommand(
                            server.createCommandSourceStack().withSuppressedOutput(),
                            "execute as " + player.getName().getString() + " run orbital give stab"
                        );
                        player.sendSystemMessage(Component.literal("Supply Drop! Received: Orbital Stab")
                            .withStyle(Style.EMPTY.withColor(0x55FFFF)), true);
                    } else {
                        Item chosen = HELPFUL_ITEMS.get(roll);
                        ItemStack reward = new ItemStack(chosen, chosen == Items.NETHERITE_BLOCK ? 2 : 1);
                        player.getInventory().add(reward);
                        player.sendSystemMessage(Component.literal("Supply Drop! Received: " + reward.getItemName().getString())
                            .withStyle(Style.EMPTY.withColor(0x55FFFF)), true);
                    }
                }
            }

            for (ServerLevel level : server.getAllLevels()) {
                for (Entity entity : level.getEntities().getAll()) {
                    if (entity instanceof Chicken bob && bob.getTags().contains(BOB_TAG)) {
                        handleBobLogic(level, bob);
                    }
                }
            }
        });
    }

    private static void handleBobLogic(ServerLevel level, Chicken bob) {
        boolean isBuff = bob.getTags().contains(BUFF_TAG);
        String title = isBuff ? "BUFF BOB" : "Baby Bob";
        int color = isBuff ? 0xFF5555 : 0xFFAA00;
        bob.setCustomName(Component.literal(title + " [" + (int)Math.ceil(bob.getHealth()) + "/" + (int)bob.getMaxHealth() + " HP]")
            .withStyle(Style.EMPTY.withColor(color).withBold(true)));

        // All mobs within 48 blocks target and swarm Bob
        AABB searchBox = bob.getBoundingBox().inflate(48.0);
        List<Mob> nearbyMobs = level.getEntitiesOfClass(Mob.class, searchBox, mob -> mob != bob && mob.isAlive());
        for (Mob mob : nearbyMobs) {
            mob.setTarget(bob);
            if (mob.distanceToSqr(bob) > 2.25) {
                mob.getNavigation().moveTo(bob, 1.25);
            }
        }

        if (!isBuff) {
            // Baby Bob: Harmless & follows nearest player everywhere
            bob.setBaby(true);
            Player nearest = level.getNearestPlayer(bob, 48.0);
            if (nearest != null && bob.distanceToSqr(nearest) > 9.0) {
                bob.getNavigation().moveTo(nearest, 1.35);
            }
        } else {
            // Buff Bob: Chases and attacks nearby mobs himself
            Mob closestMob = nearbyMobs.stream()
                .min(Comparator.comparingDouble(m -> m.distanceToSqr(bob)))
                .orElse(null);

            if (closestMob != null) {
                bob.getNavigation().moveTo(closestMob, 1.5);
                if (bob.distanceToSqr(closestMob) <= 12.25 && bob.tickCount % 15 == 0) {
                    closestMob.hurtServer(level, level.damageSources().mobAttack(bob), 18.0f);
                }
            } else {
                Player nearest = level.getNearestPlayer(bob, 48.0);
                if (nearest != null && bob.distanceToSqr(nearest) > 16.0) {
                    bob.getNavigation().moveTo(nearest, 1.35);
                }
            }
        }

        // 24-Hour Growth into Buff Chicken
        if (bob.tickCount >= GROW_UP_TICKS && !isBuff) {
            bob.addTag(BUFF_TAG);
            bob.setBaby(false);
            if (bob.getAttribute(Attributes.SCALE) != null) {
                bob.getAttribute(Attributes.SCALE).setBaseValue(2.5);
            }
            if (bob.getAttribute(Attributes.MAX_HEALTH) != null) {
                bob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(300.0);
            }
            if (bob.getAttribute(Attributes.MOVEMENT_SPEED) != null) {
                bob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.35);
            }
            bob.setHealth(300.0f);

            level.playSound(null, bob.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 1.5f, 0.8f);
            for (ServerPlayer p : level.players()) {
                p.sendSystemMessage(Component.literal("BOB GREW INTO BUFF CHICKEN! HE CAN DEFEND HIMSELF NOW!")
                    .withStyle(Style.EMPTY.withColor(0xAA0000).withBold(true)), false);
            }
        }
    }
}
