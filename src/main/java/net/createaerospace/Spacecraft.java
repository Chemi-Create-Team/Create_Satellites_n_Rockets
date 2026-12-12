package net.createaerospace;

import java.util.List;
import java.util.function.Supplier;

import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import com.simibubi.create.foundation.recipe.IRecipeTypeInfo;
import net.createaerospace.assembly.AerospaceMemberBlock;
import net.createaerospace.assembly.SatelliteAssemblyRecipe;
import net.createaerospace.assembly.SatelliteAssemblyTable;
import net.createaerospace.assembly.SatelliteBlock;
import net.createaerospace.gps.GpsReceiverItem;
import net.createaerospace.probe.PlanetaryProbeItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The spacecraft moved here from Create: Frontier Science: the satellite assembly table, the GPS and ME relay satellites, the GPS
 * receiver and the planetary probe. They have CAE IDs now; the former {@code create_frontier_science:} IDs are registry aliases, so
 * placed blocks, items and satellites in orbit carry over.
 */
public final class Spacecraft {
    public static final String CFS = "create_frontier_science";
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(CreateAerospace.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(CreateAerospace.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, CreateAerospace.MOD_ID);
    private static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, CreateAerospace.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, CreateAerospace.MOD_ID);

    public static final ResourceLocation GPS_PAYLOAD = CreateAerospace.id("gps_satellite");
    public static final ResourceLocation RELAY_PAYLOAD = CreateAerospace.id("me_relay_satellite");
    public static final ResourceLocation PROBE_PAYLOAD = CreateAerospace.id("planetary_probe");

    public static final DeferredBlock<AerospaceMemberBlock> AEROSPACE_MEMBER = BLOCKS.register("aerospace_member",
        () -> new AerospaceMemberBlock(metal().noOcclusion().noLootTable().pushReaction(PushReaction.BLOCK)));
    public static final DeferredBlock<SatelliteAssemblyTable> SATELLITE_ASSEMBLY_TABLE = BLOCKS.registerBlock("satellite_assembly_table",
        SatelliteAssemblyTable::new, metal().noOcclusion().pushReaction(PushReaction.BLOCK));
    public static final Supplier<BlockEntityType<SatelliteAssemblyTable.Entity>> SATELLITE_ASSEMBLY_ENTITY = TYPES.register("satellite_assembly_table",
        () -> BlockEntityType.Builder.of(SatelliteAssemblyTable.Entity::new, SATELLITE_ASSEMBLY_TABLE.get()).build(null));
    public static final DeferredBlock<SatelliteBlock> GPS_SATELLITE_BLOCK = BLOCKS.registerBlock("gps_satellite",
        properties -> new SatelliteBlock(properties, false), satellite());
    public static final DeferredBlock<SatelliteBlock> ME_RELAY_SATELLITE_BLOCK = BLOCKS.registerBlock("me_relay_satellite",
        properties -> new SatelliteBlock(properties, true), satellite());
    public static final Supplier<BlockEntityType<SatelliteBlock.Entity>> SATELLITE_ENTITY = TYPES.register("satellite",
        () -> BlockEntityType.Builder.of(SatelliteBlock.Entity::new, GPS_SATELLITE_BLOCK.get(), ME_RELAY_SATELLITE_BLOCK.get()).build(null));

    public static final DeferredItem<BlockItem> SATELLITE_ASSEMBLY_TABLE_ITEM = ITEMS.registerSimpleBlockItem(SATELLITE_ASSEMBLY_TABLE);
    public static final DeferredItem<Item> GPS_SATELLITE = ITEMS.registerItem("gps_satellite",
        properties -> new BlockItem(GPS_SATELLITE_BLOCK.get(), properties), new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> ME_RELAY_SATELLITE = ITEMS.registerItem("me_relay_satellite",
        properties -> new BlockItem(ME_RELAY_SATELLITE_BLOCK.get(), properties), new Item.Properties().stacksTo(1));
    public static final DeferredItem<GpsReceiverItem> GPS_RECEIVER = ITEMS.registerItem("gps_receiver",
        GpsReceiverItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<PlanetaryProbeItem> PLANETARY_PROBE = ITEMS.registerItem("planetary_probe",
        PlanetaryProbeItem::new, new Item.Properties().stacksTo(1));

    /** The recipe type of the assembly table: parts in the order the arms fit them. */
    public static final IRecipeTypeInfo SATELLITE_ASSEMBLY = new IRecipeTypeInfo() {
        private final DeferredHolder<RecipeType<?>, RecipeType<?>> type = RECIPE_TYPES.register("satellite_assembly",
            () -> RecipeType.simple(CreateAerospace.id("satellite_assembly")));
        private final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<?>> serializer = SERIALIZERS.register("satellite_assembly",
            () -> new StandardProcessingRecipe.Serializer<>(SatelliteAssemblyRecipe::new));

        @Override
        public ResourceLocation getId() {
            return CreateAerospace.id("satellite_assembly");
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T extends RecipeSerializer<?>> T getSerializer() {
            return (T) serializer.get();
        }

        @Override
        @SuppressWarnings("unchecked")
        public <I extends RecipeInput, R extends Recipe<I>> RecipeType<R> getType() {
            return (RecipeType<R>) type.get();
        }
    };

    private Spacecraft() { }

    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK);
    }

    private static BlockBehaviour.Properties satellite() {
        return metal().noOcclusion().pushReaction(PushReaction.BLOCK);
    }

    static void register(IEventBus bus) {
        for (var name : List.of("aerospace_member", "satellite_assembly_table", "gps_satellite", "me_relay_satellite")) {
            BLOCKS.addAlias(legacy(name), CreateAerospace.id(name));
        }
        for (var name : List.of("satellite_assembly_table", "gps_satellite", "me_relay_satellite", "gps_receiver", "planetary_probe")) {
            ITEMS.addAlias(legacy(name), CreateAerospace.id(name));
        }
        for (var name : List.of("satellite_assembly_table", "satellite")) {
            TYPES.addAlias(legacy(name), CreateAerospace.id(name));
        }
        RECIPE_TYPES.addAlias(legacy("satellite_assembly"), CreateAerospace.id("satellite_assembly"));
        SERIALIZERS.addAlias(legacy("satellite_assembly"), CreateAerospace.id("satellite_assembly"));
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TYPES.register(bus);
        RECIPE_TYPES.register(bus);
        SERIALIZERS.register(bus);
        SatelliteAssemblyTable.register(bus);
        AerospaceMemberBlock.register(bus);
    }

    /** Registers the satellites and the probe as payloads of CAE rockets. Call during common setup. */
    static void registerPayloads() {
        net.createaerospace.api.AerospaceApi.registerPayload(GPS_PAYLOAD, GPS_SATELLITE.get(), new SatellitePayload("gps_satellite"));
        net.createaerospace.api.AerospaceApi.registerPayload(RELAY_PAYLOAD, ME_RELAY_SATELLITE.get(), new SatellitePayload("me_relay_satellite"));
        net.createaerospace.api.AerospaceApi.registerPayload(PROBE_PAYLOAD, PLANETARY_PROBE.get(), new Probe());
    }

    /** A GPS or ME relay satellite: it remembers the dimension it was launched from (GPS and the ME relay serve the Overworld). */
    private record SatellitePayload(String item) implements net.createaerospace.api.AerospaceApi.Payload {
        @Override
        public net.minecraft.network.chat.Component name() {
            return net.minecraft.network.chat.Component.translatable("item." + CreateAerospace.MOD_ID + "." + item);
        }

        @Override
        public net.minecraft.nbt.CompoundTag deploy(net.minecraft.server.level.ServerLevel level, net.minecraft.world.item.ItemStack stack,
                net.createaerospace.api.AerospaceApi.SatelliteInfo satellite) {
            var data = new net.minecraft.nbt.CompoundTag();
            data.putString(net.createaerospace.gps.GpsService.DIMENSION, level.dimension().location().toString());
            return data;
        }
    }

    /** A planetary probe leaves Earth orbit for a Cosmonautics world; it stays in orbit as a satellite only if it cannot fly. */
    private record Probe() implements net.createaerospace.api.AerospaceApi.Payload {
        @Override
        public net.minecraft.network.chat.Component name() {
            return net.minecraft.network.chat.Component.translatable("item." + CreateAerospace.MOD_ID + ".planetary_probe");
        }

        @Override
        public int massKg(net.minecraft.world.item.ItemStack stack) {
            return net.createaerospace.probe.PlanetaryProbes.MASS_KG;
        }

        @Override
        public boolean escape(net.minecraft.server.level.ServerLevel level, net.minecraft.world.item.ItemStack stack, java.util.UUID owner,
                String ownerName, String name) {
            return net.createaerospace.probe.PlanetaryProbes.enabled()
                && net.createaerospace.probe.PlanetaryProbes.launch(level, stack, owner, ownerName);
        }
    }

    /** The former ID of something moved from Create: Frontier Science. */
    public static ResourceLocation legacy(String path) {
        return ResourceLocation.fromNamespaceAndPath(CFS, path);
    }

    /** Whether Create: Frontier Science is installed (the cleanroom, its parts in the recipes, and the probes need it). */
    public static boolean frontierScience() {
        return ModList.get().isLoaded(CFS);
    }

    /** The items shown in the creative tab: the probe only where it can fly, the ME relay only with AE2. */
    static void creativeItems(java.util.function.Consumer<Item> out) {
        out.accept(SATELLITE_ASSEMBLY_TABLE_ITEM.get());
        out.accept(GPS_SATELLITE.get());
        if (ModList.get().isLoaded("ae2")) {
            out.accept(ME_RELAY_SATELLITE.get());
        }
        out.accept(GPS_RECEIVER.get());
        if (net.createaerospace.probe.PlanetaryProbes.enabled()) {
            out.accept(PLANETARY_PROBE.get());
        }
    }
}
