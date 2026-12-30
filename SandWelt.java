package de.sandwelt;

import de.sandwelt.entity.DesertNomad;
import de.sandwelt.entity.DesertSoldier;
import de.sandwelt.entity.Sandworm;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.core.registries.Registries;
import com.mojang.serialization.Codec;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.tags.BlockTags;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.ForgeTier;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Supplier;

@Mod(SandWelt.ID)
public class SandWelt {
    public static final String ID = "sandwelt";

    public static final ResourceKey<Level> DESERT_PLANET =
            ResourceKey.create(Registries.DIMENSION, new ResourceLocation(ID, "desert_planet"));

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(ForgeRegistries.FEATURES, ID);
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> BUILDINGS =
            FEATURES.register("buildings", CommonEvents.WorldFeature::new);

    // Bloecke
    public static final RegistryObject<Block> SAND_CONCRETE = block("sand_concrete", () -> new Block(stone()));
    public static final RegistryObject<Block> PALACE_STONE = block("palace_stone", () -> new Block(stone()));
    public static final RegistryObject<Block> DARK_METAL = block("dark_metal",
            () -> new Block(BlockBehaviour.Properties.of().strength(4f, 8f).sound(SoundType.METAL)));
    public static final RegistryObject<Block> THUMPER = block("thumper",
            () -> new ThumperBlock(BlockBehaviour.Properties.of().strength(2f, 6f).sound(SoundType.METAL)));

    public static final RegistryObject<Block> GRAY_DOOR = BLOCKS.register("gray_door",
            () -> new DoorBlock(BlockBehaviour.Properties.of().strength(3f).sound(SoundType.METAL).noOcclusion(),
                    BlockSetType.SPRUCE));
    public static final RegistryObject<Item> GRAY_DOOR_ITEM = ITEMS.register("gray_door",
            () -> new DoubleHighBlockItem(GRAY_DOOR.get(), new Item.Properties()));

    public static final RegistryObject<Block> SAND_CONCRETE_STAIRS = block("sand_concrete_stairs",
            () -> new StairBlock(() -> SAND_CONCRETE.get().defaultBlockState(), stone()));
    public static final RegistryObject<Block> PALACE_STONE_STAIRS = block("palace_stone_stairs",
            () -> new StairBlock(() -> PALACE_STONE.get().defaultBlockState(), stone()));

    public static final RegistryObject<EntityType<CommonEvents.Ornithopter>> ORNITHOPTER = ENTITIES.register("ornithopter",
            () -> EntityType.Builder.of(CommonEvents.Ornithopter::new, MobCategory.MISC).sized(6f, 3.5f)
                    .clientTrackingRange(10).build("ornithopter"));
    public static final RegistryObject<Item> ORNITHOPTER_EGG = ITEMS.register("ornithopter_spawn_egg",
            () -> new ForgeSpawnEggItem(ORNITHOPTER, 0x34363c, 0xc8a870, new Item.Properties()));

    public static final RegistryObject<EntityType<CommonEvents.Warlord>> WARLORD = ENTITIES.register("warlord",
            () -> EntityType.Builder.of(CommonEvents.Warlord::new, MobCategory.MONSTER).sized(1.6f, 4.4f)
                    .clientTrackingRange(10).build("warlord"));
    public static final RegistryObject<Item> WARLORD_EGG = ITEMS.register("warlord_spawn_egg",
            () -> new ForgeSpawnEggItem(WARLORD, 0x17121a, 0xd9cfc3, new Item.Properties()));

    public static final RegistryObject<EntityType<CommonEvents.Rocket>> ROCKET = ENTITIES.register("rocket",
            () -> EntityType.Builder.<CommonEvents.Rocket>of(CommonEvents.Rocket::new, MobCategory.MISC)
                    .sized(0.6f, 0.6f).clientTrackingRange(8).updateInterval(5).build("rocket"));
    public static final RegistryObject<Block> TRIBE_BANNER = block("tribe_banner",
            () -> new CommonEvents.TribeBanner(BlockBehaviour.Properties.of().strength(1f).noOcclusion()
                    .sound(SoundType.WOOD)));
    public static final RegistryObject<Item> TRIBE_BOOK = ITEMS.register("tribe_book",
            () -> new CommonEvents.TribeBook(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> SIEVE = ITEMS.register("sieve",
            () -> new CommonEvents.Sieve(new Item.Properties().durability(128)));
    public static final RegistryObject<Item> IMPURE_DUST = ITEMS.register("impure_dust",
            () -> new Item(new Item.Properties()));

    public static final DeferredRegister<net.minecraft.world.level.block.entity.BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ID);
    public static final RegistryObject<net.minecraft.world.level.block.entity.BlockEntityType<CommonEvents.BannerEntity>> BANNER_ENTITY =
            BLOCK_ENTITIES.register("tribe_banner", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder
                    .of(CommonEvents.BannerEntity::new, TRIBE_BANNER.get()).build(null));
    public static final RegistryObject<Block> OIL_DEPOSIT = block("oil_deposit",
            () -> new Block(BlockBehaviour.Properties.of().strength(1f).sound(SoundType.SAND)));
    public static final RegistryObject<Block> REFINERY = block("refinery",
            () -> new CommonEvents.Refinery(BlockBehaviour.Properties.of().strength(-1f, 3600000f).sound(SoundType.METAL)));
    public static final RegistryObject<Item> CRUDE_OIL = ITEMS.register("crude_oil", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> FUEL = ITEMS.register("fuel", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> RAW_WORM_MEAT = ITEMS.register("raw_worm_meat",
            () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(4).saturationMod(0.4f).meat().build())));
    public static final RegistryObject<EntityType<CommonEvents.BabyWorm>> BABY_WORM = ENTITIES.register("baby_worm",
            () -> EntityType.Builder.of(CommonEvents.BabyWorm::new, MobCategory.CREATURE).sized(0.9f, 0.45f).build("baby_worm"));
    public static final RegistryObject<Item> BABY_WORM_ITEM = ITEMS.register("baby_worm",
            () -> new CommonEvents.BabyWormItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> BABY_WORM_EGG = ITEMS.register("baby_worm_spawn_egg",
            () -> new ForgeSpawnEggItem(BABY_WORM, 0xc89c68, 0x6a3020, new Item.Properties()));
    public static final RegistryObject<Item> WATER_OF_LIFE = ITEMS.register("water_of_life",
            () -> new CommonEvents.WaterOfLife(new Item.Properties().stacksTo(1)));

    public static final DeferredRegister<Codec<? extends DensityFunction>> DENSITY =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, ID);
    public static final RegistryObject<Codec<? extends DensityFunction>> CITY_MASK =
            DENSITY.register("city_mask", () -> CommonEvents.CityMask.CODEC.codec());

    // Entities
    public static final RegistryObject<EntityType<DesertSoldier>> SOLDIER = ENTITIES.register("desert_soldier",
            () -> EntityType.Builder.of(DesertSoldier::new, MobCategory.MONSTER).sized(0.6f, 1.95f).build("desert_soldier"));
    public static final RegistryObject<EntityType<DesertNomad>> NOMAD = ENTITIES.register("desert_nomad",
            () -> EntityType.Builder.of(DesertNomad::new, MobCategory.CREATURE).sized(0.6f, 1.95f).build("desert_nomad"));
    public static final RegistryObject<EntityType<Sandworm>> SANDWORM = ENTITIES.register("sandworm",
            () -> EntityType.Builder.of(Sandworm::new, MobCategory.MONSTER).sized(3.5f, 3.5f)
                    .clientTrackingRange(12).build("sandworm"));

    // Waffen: Schaden = 1 + Tier-Bonus + Zusatz
    private static final Tier BLACK_TIER = new ForgeTier(2, 700, 6.5f, 2.5f, 12,
            BlockTags.NEEDS_IRON_TOOL, () -> Ingredient.of(net.minecraft.world.item.Items.IRON_INGOT));
    private static final Tier BONE_TIER = new ForgeTier(3, 1800, 8f, 4f, 15,
            BlockTags.NEEDS_DIAMOND_TOOL, () -> Ingredient.of(SandWelt.WORM_TOOTH.get()));

    public static final RegistryObject<Item> BLACK_SWORD = ITEMS.register("black_longsword",
            () -> new SwordItem(BLACK_TIER, 3, -2.4f, new Item.Properties()));
    public static final RegistryObject<Item> BONE_DAGGER = ITEMS.register("bone_dagger",
            () -> new SwordItem(BONE_TIER, 3, -1.6f, new Item.Properties()));
    public static final RegistryObject<Item> WORM_TOOTH = ITEMS.register("worm_tooth",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> WORM_HOOK = ITEMS.register("worm_hook",
            () -> new Item(new Item.Properties().durability(64)) {
                @Override
                public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
                    if (player.getVehicle() instanceof Sandworm worm) {
                        if (!level.isClientSide) worm.attackCommand();
                        player.getCooldowns().addCooldown(this, 30);
                        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
                    }
                    if (player instanceof net.minecraft.server.level.ServerPlayer master && Sandworm.summonStored(master)) {
                        return InteractionResultHolder.consume(player.getItemInHand(hand));
                    }
                    return super.use(level, player, hand);
                }
            });

    // Ruestungen
    public static final RegistryObject<Item> BLACK_HELMET = armor("black_helmet", ModArmor.BLACK, ArmorItem.Type.HELMET);
    public static final RegistryObject<Item> BLACK_CHEST = armor("black_chestplate", ModArmor.BLACK, ArmorItem.Type.CHESTPLATE);
    public static final RegistryObject<Item> BLACK_LEGS = armor("black_leggings", ModArmor.BLACK, ArmorItem.Type.LEGGINGS);
    public static final RegistryObject<Item> BLACK_BOOTS = armor("black_boots", ModArmor.BLACK, ArmorItem.Type.BOOTS);
    public static final RegistryObject<Item> SUIT_HELMET = armor("suit_helmet", ModArmor.SUIT, ArmorItem.Type.HELMET);
    public static final RegistryObject<Item> SUIT_CHEST = armor("suit_chestplate", ModArmor.SUIT, ArmorItem.Type.CHESTPLATE);
    public static final RegistryObject<Item> SUIT_LEGS = armor("suit_leggings", ModArmor.SUIT, ArmorItem.Type.LEGGINGS);
    public static final RegistryObject<Item> SUIT_BOOTS = armor("suit_boots", ModArmor.SUIT, ArmorItem.Type.BOOTS);

    public static final RegistryObject<Item> ENERGY_DUST = ITEMS.register("energy_dust",
            () -> new EnergyDustItem(new Item.Properties().food(new FoodProperties.Builder()
                    .nutrition(0).saturationMod(0f).alwaysEat()
                    .effect(() -> new MobEffectInstance(MobEffects.NIGHT_VISION, 600), 1f)
                    .effect(() -> new MobEffectInstance(MobEffects.DAMAGE_BOOST, 600), 1f)
                    .build())));
    public static final RegistryObject<Item> STAR_COMPASS = ITEMS.register("star_compass",
            () -> new StarCompassItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> SOLDIER_EGG = ITEMS.register("desert_soldier_spawn_egg",
            () -> new ForgeSpawnEggItem(SOLDIER, 0x111111, 0xd9cfc3, new Item.Properties()));
    public static final RegistryObject<Item> NOMAD_EGG = ITEMS.register("desert_nomad_spawn_egg",
            () -> new ForgeSpawnEggItem(NOMAD, 0xc8a870, 0x2a8cff, new Item.Properties()));
    public static final RegistryObject<Item> WORM_EGG = ITEMS.register("sandworm_spawn_egg",
            () -> new ForgeSpawnEggItem(SANDWORM, 0x9a7448, 0x3a1a10, new Item.Properties()));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.sandwelt"))
                    .icon(() -> new ItemStack(BONE_DAGGER.get()))
                    .displayItems((params, out) -> ITEMS.getEntries().forEach(i -> out.accept(i.get())))
                    .build());

    public SandWelt() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        TABS.register(bus);
        FEATURES.register(bus);
        BLOCK_ENTITIES.register(bus);
        DENSITY.register(bus);
    }

    private static BlockBehaviour.Properties stone() {
        return BlockBehaviour.Properties.of().strength(2f, 8f).sound(SoundType.STONE);
    }

    private static RegistryObject<Block> block(String name, Supplier<Block> supplier) {
        RegistryObject<Block> block = BLOCKS.register(name, supplier);
        ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    private static RegistryObject<Item> armor(String name, ArmorMaterial material, ArmorItem.Type type) {
        return ITEMS.register(name, () -> new ArmorItem(material, type, new Item.Properties()));
    }
}
