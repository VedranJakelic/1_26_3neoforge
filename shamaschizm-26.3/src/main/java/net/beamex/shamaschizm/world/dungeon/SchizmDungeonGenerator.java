package net.beamex.shamaschizm.world.dungeon;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.beamex.shamaschizm.Shamaschizm;
import net.beamex.shamaschizm.garden.GardenData;
import net.beamex.shamaschizm.illusionist.Illusionists;
import net.beamex.shamaschizm.localportal.Doorway;
import net.beamex.shamaschizm.localportal.DoorwayData;
import net.beamex.shamaschizm.serpent.Serpents;
import net.beamex.shamaschizm.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.FluidTags;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.beamex.shamaschizm.world.block.SchizmStoneRegistration;
import net.beamex.shamaschizm.world.block.SchizmPortalBlock;
import net.beamex.shamaschizm.registry.ModBlocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.VaultBlock;
import net.minecraft.world.level.block.entity.vault.VaultBlockEntity;
import net.minecraft.world.level.block.entity.vault.VaultConfig;
import net.minecraft.world.level.block.entity.vault.VaultState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.beamex.shamaschizm.plantedsword.PlantedSwordEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.storage.loot.LootTable;

/** Bounded planning with server-thread world validation and placement. */
public final class SchizmDungeonGenerator {
    /** Sends placed states to clients without onPlace, neighbor, wire-shape, or redstone updates. */
    private static final int QUIET_STRUCTURE_FLAGS = Block.UPDATE_CLIENTS
            | Block.UPDATE_KNOWN_SHAPE
            | Block.UPDATE_SKIP_SHAPE_UPDATE_ON_WIRE
            | Block.UPDATE_SKIP_ON_PLACE;
    public static final int ADDITIONAL_ROOMS = 50;
    // Does not include the spawn room, which already requires an exit.
    public static final int FIRST_ROOMS_WITH_EXITS = 15;
    public static final int FAILED_SEARCHES_PER_EXIT = 5;
    public static final int DEAD_END_ATTEMPTS_PER_EXIT = 18;
    public static final int MAX_LOOP_ROOMS = 15;
    public static final int MAX_SUCCESSFUL_LOOPS = 9;
    public static final int MAX_LOOP_PAIR_ATTEMPTS = 24;
    public static final int MAX_LOOP_SEARCH_NODES_PER_PAIR = 2_000;
    public static final int MAX_LOOP_BEAM_WIDTH = 96;
    public static final int MAX_LOOP_PATHS_PER_FRONTIER = 3;
    public static final int MAX_LOOP_CANDIDATES = 64;
    public static final int MAX_LOOP_CANDIDATES_PER_PAIR = 3;
    public static final int MAX_LOOP_SELECTION_NODES = 20_000;
    public static final int MAX_ROOM_WIDTH = 128;
    public static final int MAX_ROOM_HEIGHT = 128;
    private static final String GRAND_ROOM_TAG = "grand";
    private static final float GRAND_RIDER_CHANCE = 0.15F;
    // Finite spatial boundary for ordinary rooms and garden extension branches.
    public static final int RESERVATION_RADIUS = (ADDITIONAL_ROOMS + 1) * MAX_ROOM_WIDTH;

    private static final ResourceKey<LootTable> SCHIZM_VAULT_LOOT = ResourceKey.create(
            Registries.LOOT_TABLE, Shamaschizm.id("chests/schizm_vault"));
    private static final VaultConfig SCHIZM_VAULT_CONFIG = new VaultConfig(
            SCHIZM_VAULT_LOOT,
            4.0D,
            4.5D,
            new ItemStack(Items.TRIAL_KEY),
            java.util.Optional.empty());
    private static final VaultConfig SCHIZM_OMINOUS_VAULT_CONFIG = new VaultConfig(
            SCHIZM_VAULT_LOOT,
            4.0D,
            4.5D,
            new ItemStack(Items.OMINOUS_TRIAL_KEY),
            java.util.Optional.empty());

    private record Exit(BlockPos local, Direction outward, boolean cyan) {
        Exit(BlockPos local, Direction outward) { this(local, outward, false); }
    }
    private record PortalMarker(BlockPos local, Direction towardLime, BlockPos lime) {}
    private record Room(DungeonRoomConfig.Entry entry, String name, StructureTemplate template, BlockPos entrance,
                        List<Exit> exits, List<BlockPos> markers, List<BlockPos> vaults,
                        List<BlockPos> serpentMarkers, List<BlockPos> illusionistMarkers,
                        List<BlockPos> limeMarkers, List<PortalMarker> portals, BlockPos cyan, Direction entranceFace) {}
    private record GeneratedPortal(Placed room, Doorway doorway) {}
    private record PortalPair(Doorway first, Doorway second) {}
    private record Placed(Room room, BlockPos origin, Rotation rotation, BoundingBox box) {}
    private record OpenExit(Placed parent, BlockPos position, Direction outward, boolean cyan) {}
    public record Result(boolean placed, int additionalRooms) {}

    /** One immutable configuration snapshot and one selected start, shared with the teleporter. */
    public static final class Prepared {
        private final DungeonRoomConfig config;
        private final Room start;
        private final List<Room> choices;
        private Prepared(DungeonRoomConfig config, Room start, List<Room> choices) {
            this.config = config;
            this.start = start;
            this.choices = List.copyOf(choices);
        }
        public StructureTemplate startTemplate() { return start.template; }
        public String startName() { return start.name; }
        public BlockPos startExit() { return start.exits.getFirst().local; }
    }

    private record RoomKey(DungeonRoomConfig.Entry entry, boolean start, StructureTemplate template) {}
    private static Object resources;
    private static DungeonRoomConfig cachedConfig;
    private static final Map<RoomKey,Room> ROOMS = new HashMap<>();
    private static final Map<StructureTemplate,Map<Rotation,BoundingBox>> BOUNDS = new java.util.concurrent.ConcurrentHashMap<>();
    static void invalidateCaches() { resources=null; cachedConfig=null; ROOMS.clear(); BOUNDS.clear(); TemplateSlices.clear(); }
    private static void resourceCache(ServerLevel level) {
        Object current=level.getServer().getResourceManager();
        if(resources!=current){invalidateCaches();resources=current;}
    }
    private static DungeonRoomConfig configuration(ServerLevel level) throws java.io.IOException {
        resourceCache(level);
        if(cachedConfig==null)try(var reader=level.getServer().getResourceManager().openAsReader(Shamaschizm.id("dungeon/rooms.json"))){cachedConfig=DungeonRoomConfig.read(reader);}
        return cachedConfig;
    }
    /** Called once per new dungeon; existing saved destinations bypass configuration loading. */
    public static Prepared prepare(ServerLevel level, int bottomY, long seed) {
        long started=System.nanoTime();
        try {
            DungeonRoomConfig config = configuration(level);
            List<Room> starts = new ArrayList<>();
            List<Double> weights = new ArrayList<>();
            for (var entry : config.spawnRooms()) {
                starts.add(load(level, entry, true));
                weights.add(config.weight(entry, bottomY, null));
            }
            int selected = DungeonRoomConfig.chooseIndex(weights, new Random(seed));
            if (selected < 0) throw new IllegalArgumentException("All spawn rooms have zero weight at Y=" + bottomY);
            List<Room> choices = new ArrayList<>();
            for (var entry : config.rooms()) {
                if(entry.template().equals("shamaschizm:entrance2") || entry.template().equals("shamaschizm:arena2") || entry.template().equals("shamaschizm:arena1"))continue;
                choices.add(load(level, entry, false));
            }
            Shamaschizm.LOGGER.info("Schizm template preparation: {} ms, {} choices",(System.nanoTime()-started)/1_000_000,choices.size());
            return new Prepared(config, starts.get(selected), choices);
        } catch (Exception exception) {
            Shamaschizm.LOGGER.error("Schizm dungeon configuration/templates invalid: {}", exception.toString());
            return null;
        }
    }

    private static final class Planning {
        int stageBase;
        final Set<Placed> closed = new HashSet<>();
        OpenExit protectedExit;
        final Map<Long,Boolean> solidSections = new HashMap<>();
    }
    private static final ThreadLocal<Planning> PLANNING = new ThreadLocal<>();
    private static int stageSize(List<Placed> layout){var p=PLANNING.get();return layout.size()-(p==null?0:p.stageBase);}

    private SchizmDungeonGenerator() {}

    private static StructurePlaceSettings settings(Rotation rotation) {
        // Dungeon rooms may contain persistent architectural entities such as
        // animated gates. They must be placed together with the room blocks.
        return new StructurePlaceSettings().setRotation(rotation).setIgnoreEntities(false)
                .setKnownShape(true)
                .addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK)
                .addProcessor(new GiantWisdomAnchorProcessor());
    }

    private static BlockPos rotate(BlockPos point, Rotation rotation) {
        return StructureTemplate.transform(point, Mirror.NONE, rotation, BlockPos.ZERO);
    }

    private static Placed placed(Room room, BlockPos origin, Rotation rotation) {
        var rotations=BOUNDS.get(room.template);
        var b=rotations==null?room.template.getBoundingBox(settings(rotation),BlockPos.ZERO):rotations.get(rotation);
        return new Placed(room, origin, rotation, new BoundingBox(b.minX()+origin.getX(),b.minY()+origin.getY(),b.minZ()+origin.getZ(),b.maxX()+origin.getX(),b.maxY()+origin.getY(),b.maxZ()+origin.getZ()));
    }

    private static Room load(ServerLevel level, DungeonRoomConfig.Entry entry, boolean start) {
        WorkerInput worker=WORKER.get();
        if(worker!=null)return worker.rooms.get(new LoadKey(entry,start));
        resourceCache(level);
        String name = entry.template();
        StructureTemplate template = level.getStructureTemplateManager().get(Identifier.parse(name))
                .orElseThrow(() -> new IllegalArgumentException("Missing structure: " + name));
        RoomKey key=new RoomKey(entry,start,template);
        Room cached=ROOMS.get(key);
        if(cached==null){cached=loadTemplate(level,entry,start,template);ROOMS.put(key,cached);}
        return cached;
    }
    private static Room loadTemplate(ServerLevel level,DungeonRoomConfig.Entry entry,boolean start,StructureTemplate template){
        BOUNDS.computeIfAbsent(template,t->{
            Map<Rotation,BoundingBox> bounds=new java.util.EnumMap<>(Rotation.class);
            for(Rotation r:Rotation.values())bounds.put(r,t.getBoundingBox(settings(r),BlockPos.ZERO));
            return Map.copyOf(bounds);
        });
        String name=entry.template();
        var size = template.getSize();
        if (size.getX() < 3 || size.getZ() < 3 || size.getY() < 3
                || size.getX() > MAX_ROOM_WIDTH || size.getZ() > MAX_ROOM_WIDTH
                || size.getY() > MAX_ROOM_HEIGHT) {
            throw new IllegalArgumentException(name + ": expected dimensions 3..128 x 3..128 x 3..128");
        }
        var green = template.filterBlocks(BlockPos.ZERO, settings(Rotation.NONE), Blocks.WOOL.green());
        var red = template.filterBlocks(BlockPos.ZERO, settings(Rotation.NONE), Blocks.WOOL.red());
        var cyanMarkers = woolMarkers(template, Blocks.WOOL.cyan());
        if (cyanMarkers.size() > 1) throw new IllegalArgumentException(name + ": at most one cyan marker is supported");
        BlockPos cyan = cyanMarkers.isEmpty() ? null : cyanMarkers.getFirst();
        if (cyan != null && face(cyan, size.getX(), size.getZ(), name) != Direction.WEST)
            throw new IllegalArgumentException(name + ": cyan marker must be on west wall (local X=0), away from corners");
        if ((!start && (green.size() > 1 || (green.isEmpty() && cyan == null))) || (start && !green.isEmpty())) {
            throw new IllegalArgumentException(name + ": requires " + (start ? "zero" : "one (or zero when a cyan entrance exists)") + " green markers");
        }
        BlockPos entrance = green.isEmpty() ? null : green.getFirst().pos();
        if (entrance != null && face(entrance, size.getX(), size.getZ(), name) != Direction.NORTH) {
            throw new IllegalArgumentException(name + ": green entrance must be on north wall (local Z=0)");
        }
        List<Exit> exits = new ArrayList<>();
        List<BlockPos> markers = new ArrayList<>();
        if (entrance != null) markers.add(entrance);
        for (var block : red) {
            exits.add(new Exit(block.pos(), face(block.pos(), size.getX(), size.getZ(), name)));
            markers.add(block.pos());
        }
        if (start && (exits.size() != 1 || exits.getFirst().outward != Direction.NORTH)) {
            throw new IllegalArgumentException(name + ": requires exactly one red marker on north wall");
        }
        if (cyan != null) {
            exits.add(new Exit(cyan, Direction.WEST, true));
            markers.add(cyan);
        }
        List<BlockPos> vaults = template.filterBlocks(
                        BlockPos.ZERO, settings(Rotation.NONE), Blocks.VAULT)
                .stream().map(StructureTemplate.StructureBlockInfo::pos).toList();
        List<BlockPos> serpentMarkers = woolMarkers(template, Blocks.WOOL.blue());
        List<BlockPos> illusionistMarkers = woolMarkers(template, Blocks.WOOL.magenta());
        List<BlockPos> limeMarkers = woolMarkers(template, Blocks.WOOL.lime());
        Set<BlockPos> limePositions = new HashSet<>(limeMarkers);
        List<PortalMarker> portals = new ArrayList<>();
        for (BlockPos purple : woolMarkers(template, Blocks.WOOL.purple())) {
            List<Direction> facing = new ArrayList<>();
            for (Direction direction : List.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST)) {
                if (limePositions.contains(purple.relative(direction))) facing.add(direction);
            }
            if (facing.size() != 1) {
                throw new IllegalArgumentException(name + ": purple portal marker at " + purple
                        + " requires exactly one horizontally adjacent lime wool block");
            }
            Direction direction = facing.getFirst();
            portals.add(new PortalMarker(purple, direction, purple.relative(direction)));
        }
        return new Room(entry, name, template, entrance, List.copyOf(exits),
                List.copyOf(markers), vaults, serpentMarkers, illusionistMarkers,
                limeMarkers, List.copyOf(portals), cyan, Direction.NORTH);
    }

    private static List<BlockPos> woolMarkers(StructureTemplate template, Block wool) {
        return template.filterBlocks(BlockPos.ZERO, settings(Rotation.NONE), wool)
                .stream().map(StructureTemplate.StructureBlockInfo::pos).toList();
    }

    private static Direction face(BlockPos p, int width, int depth, String name) {
        List<Direction> faces = new ArrayList<>();
        if (p.getZ() == 0) faces.add(Direction.NORTH);
        if (p.getZ() == depth - 1) faces.add(Direction.SOUTH);
        if (p.getX() == 0) faces.add(Direction.WEST);
        if (p.getX() == width - 1) faces.add(Direction.EAST);
        if (faces.size() != 1) throw new IllegalArgumentException(
                name + ": marker " + p + " must be on exactly one outer wall, away from corners");
        return faces.getFirst();
    }

    private static void addExits(Placed room, List<OpenExit> frontier) {
        for (Exit exit : room.room.exits) {
            frontier.add(new OpenExit(room, room.origin.offset(rotate(exit.local, room.rotation)),
                    room.rotation.rotate(exit.outward), exit.cyan));
        }
    }

    private static boolean hasEarlyBranch(List<Placed> layout) {
        return layout.stream().skip(PLANNING.get()==null?0:PLANNING.get().stageBase+1).limit(4).anyMatch(room -> room.room.exits.size() > 2) || (PLANNING.get()!=null&&PLANNING.get().stageBase==0&&layout.getFirst().room.exits.size()>2);
    }

    /** Bounded weighted search of the first five rooms; failed branches change no world blocks. */
    private static boolean planEarlyBranch(ServerLevel level, List<Placed> layout,
                                           List<OpenExit> frontier, Prepared prepared,
                                           Random random, BlockPos center, int[] budget) {
        if (hasEarlyBranch(layout)) return true;
        if (stageSize(layout) >= 5 || frontier.isEmpty() || budget[0] <= 0) return false;
        List<OpenExit> exits = new ArrayList<>(frontier);
        Collections.shuffle(exits, random);
        for (OpenExit exit : exits) {
            List<Placed> candidates = new ArrayList<>();
            List<Double> weights = new ArrayList<>();
            for (Room room : prepared.choices) {
                if (relicAlreadyPlaced(room, layout)) continue;
                if (room.name.equals("shamaschizm:garden1")) continue;
                Placed candidate = attach(room, exit);
                if (candidate == null || candidate.room.exits.isEmpty()) continue;
                if (stageSize(layout) == 4 && candidate.room.exits.size() <= 2) continue;
                double weight = prepared.config.weight(room.entry, candidate.box.minY(), exit.parent.room.entry.tag());
                if (weight > 0) { candidates.add(candidate); weights.add(weight); }
            }
            while (!candidates.isEmpty() && budget[0] > 0) {
                int selected = DungeonRoomConfig.chooseIndex(weights, random);
                if (selected < 0) break;
                Placed candidate = candidates.remove(selected);
                weights.remove(selected);
                budget[0]--;
                if (!available(level, candidate, exit, layout, center)) continue;
                List<Placed> trialLayout = new ArrayList<>(layout);
                List<OpenExit> trialFrontier = new ArrayList<>(frontier);
                trialLayout.add(candidate);
                trialFrontier.remove(exit);
                addExits(candidate, trialFrontier);
                if (planEarlyBranch(level, trialLayout, trialFrontier, prepared, random, center, budget)) {
                    layout.clear();
                    layout.addAll(trialLayout);
                    frontier.clear();
                    frontier.addAll(trialFrontier);
                    return true;
                }
            }
        }
        return false;
    }

    /** Per-template and per-dungeon; failed speculative branches do not consume relics. */
    private static boolean relicAlreadyPlaced(Room candidate, List<Placed> layout) {
        return layout.stream().anyMatch(existing -> candidate.name.equals(existing.room.name)
                && ("relic".equals(candidate.entry.tag()) || "relic".equals(existing.room.entry.tag())));
    }
    private static boolean relicsOverlap(List<Placed> first, List<Placed> second) {
        return first.stream().anyMatch(room -> relicAlreadyPlaced(room.room, second));
    }

    /** Allows only the shared connection wall with the parent; no other box overlap. */
    private static boolean fits(Placed candidate, OpenExit connection, List<Placed> layout) {
        if (relicAlreadyPlaced(candidate.room, layout)) return false;
        for (Placed other : layout) {
            if (!candidate.box.intersects(other.box)) continue;
            if (other != connection.parent) return false;
            BoundingBox a = candidate.box;
            BoundingBox b = other.box;
            int coordinate = connection.outward.getAxis() == Direction.Axis.X
                    ? connection.position.getX() : connection.position.getZ();
            int low = connection.outward.getAxis() == Direction.Axis.X
                    ? Math.max(a.minX(), b.minX()) : Math.max(a.minZ(), b.minZ());
            int high = connection.outward.getAxis() == Direction.Axis.X
                    ? Math.min(a.maxX(), b.maxX()) : Math.min(a.maxZ(), b.maxZ());
            if (low != coordinate || high != coordinate) return false;
        }
        return true;
    }

    private static boolean untouched(ServerLevel level, BoundingBox box) {
        WorkerInput worker=WORKER.get();
        if(worker!=null)return worker.check.apply(box);
        return untouchedWorld(level,box);
    }
    static boolean untouchedWorld(ServerLevel level, BoundingBox box) {
        if (box.minY() < level.getMinY() || box.maxY() > level.getMaxY()
                || !level.getWorldBorder().isWithinBounds(new BlockPos(box.minX(), box.minY(), box.minZ()))
                || !level.getWorldBorder().isWithinBounds(new BlockPos(box.maxX(), box.maxY(), box.maxZ()))) return false;
        Planning planning=PLANNING.get();
        for(int cx=box.minX()>>4;cx<=box.maxX()>>4;cx++)for(int cz=box.minZ()>>4;cz<=box.maxZ()>>4;cz++){
            var chunk=level.getChunk(cx,cz);
            for(BlockPos pos:chunk.getBlockEntities().keySet())if(box.isInside(pos))return false;
            for(int sy=box.minY()>>4;sy<=box.maxY()>>4;sy++){
                int sectionIndex=level.getSectionIndex(sy<<4);
                if(sectionIndex<0||sectionIndex>=chunk.getSections().length)return false;
                var section=chunk.getSection(sectionIndex);
                long key=net.minecraft.core.SectionPos.asLong(cx,sy,cz);
                Boolean solid=planning==null?null:planning.solidSections.get(key);
                if(solid==null){solid=!section.maybeHas(state->!state.is(SchizmStoneRegistration.SCHIZM_STONE)&&!state.is(Blocks.STONE));if(planning!=null)planning.solidSections.put(key,solid);}
                if(solid)continue;
                for(int y=Math.max(box.minY(),sy<<4);y<=Math.min(box.maxY(),(sy<<4)+15);y++)
                for(int x=Math.max(box.minX(),cx<<4);x<=Math.min(box.maxX(),(cx<<4)+15);x++)
                for(int z=Math.max(box.minZ(),cz<<4);z<=Math.min(box.maxZ(),(cz<<4)+15);z++){
                    BlockState state=section.getBlockState(x&15,y&15,z&15);
                    if(!state.is(SchizmStoneRegistration.SCHIZM_STONE)&&!state.is(Blocks.STONE))return false;
                }
            }
        }
        return true;
    }

    /** Plans before touching the world. Repeated room types are allowed. */
    public static Result generate(ServerLevel level, BlockPos origin) {
        Prepared prepared = prepare(level, origin.getY(), level.getSeed() ^ origin.asLong());
        return prepared == null ? new Result(false, 0) : generate(level, origin, prepared);
    }

    public static Result generate(ServerLevel level, BlockPos origin, Prepared prepared) {
        Planning previous=PLANNING.get();PLANNING.set(new Planning());
        long started=System.nanoTime();
        try{return generatePlan(level, origin, prepared, true);}
        finally{Shamaschizm.LOGGER.info("Schizm generation until entry ready: {} ms",(System.nanoTime()-started)/1_000_000);if(previous==null)PLANNING.remove();else PLANNING.set(previous);}
    }

    private static Result generatePlan(ServerLevel level, BlockPos origin, Prepared prepared,
                                       boolean allowCyanFallback) {
        Plan plan=plan(level,origin,prepared,allowCyanFallback);
        if(plan==null)return new Result(false,0);
        List<Placed> layout=plan.layout;Random random=plan.random;
        long placementStarted=System.nanoTime();
        PendingBuild build=new PendingBuild(level,origin,layout);
        List<Placed> initialRooms=new ArrayList<>();
        try {
            for(int i=0;i<layout.size();i++)if(build.done.get(i)){
                build.place(level,i,null);initialRooms.add(layout.get(i));
            }
            finishRooms(level,initialRooms,layout,random,true);
        } catch(RuntimeException failure) {
            for(Placed rollback:layout){
                var b=rollback.box;
                for(BlockPos p:BlockPos.betweenClosed(b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ()))
                    level.setBlock(p,SchizmStoneRegistration.SCHIZM_STONE.defaultBlockState(),QUIET_STRUCTURE_FLAGS);
            }
            Shamaschizm.LOGGER.error("Initial dungeon placement failed at {}; player entry aborted",origin,failure);
            return new Result(false,0);
        }
        build.sealFrontiers(level);
        registerRouteLocks(level,layout);
        if(build.done.cardinality()==layout.size()){finishRoute(level,layout);build.routeFinalized=true;}
        if(build.done.cardinality()<layout.size())DungeonBuildQueue.get(level).add(Long.toUnsignedString(origin.asLong()),build);
        Shamaschizm.LOGGER.info("Schizm staged dungeon at {}: {} rooms ready, {} planned; snapshot/initial placement {} ms",origin,initialRooms.size(),layout.size(),(System.nanoTime()-placementStarted)/1_000_000);
        return new Result(true,layout.size()-1);
    }
    static List<BoundingBox> boxes(Plan plan){return plan.layout.stream().map(Placed::box).toList();}
    static String fingerprint(ServerLevel level){
        try{
            var digest=java.security.MessageDigest.getInstance("SHA-256");
            var config=configuration(level);
            StringBuilder canonical=new StringBuilder("two-stage-optimization-v1:").append(config.sameTagMultiplier());
            config.tags().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e->canonical.append(e.getKey()).append(e.getValue()));
            canonical.append(config.spawnRooms()).append(config.rooms());
            digest.update(canonical.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            var names=new java.util.TreeSet<String>();config.spawnRooms().forEach(e->names.add(e.template()));config.rooms().forEach(e->names.add(e.template()));
            names.addAll(List.of("shamaschizm:arena1","shamaschizm:entrance2","shamaschizm:arena2","shamaschizm:garden1"));
            try(var out=new java.io.DataOutputStream(new java.security.DigestOutputStream(java.io.OutputStream.nullOutputStream(),digest))){
                for(String name:names){out.writeUTF(name);var template=level.getStructureTemplateManager().get(Identifier.parse(name)).orElseThrow();net.minecraft.nbt.NbtIo.write(template.save(new net.minecraft.nbt.CompoundTag()),out);}
            }
            return java.util.HexFormat.of().formatHex(digest.digest());
        }catch(Exception ex){throw new IllegalStateException("Cannot fingerprint room resources",ex);}
    }
    record Plan(BlockPos origin,List<Placed> layout,Random random) {}
    private record LoadKey(DungeonRoomConfig.Entry entry,boolean start) {}
    private record WorkerInput(long seed,boolean allRelics,Map<LoadKey,Room> rooms,
            java.util.function.Function<BoundingBox,Boolean> check) {}
    private static final ThreadLocal<WorkerInput> WORKER=new ThreadLocal<>();
    static java.util.function.Supplier<Plan> planner(ServerLevel level,BlockPos origin,Prepared prepared,
            java.util.function.Function<BoundingBox,Boolean> check) {
        Map<LoadKey,Room> rooms=new HashMap<>();
        String tag=prepared.start.entry.tag();
        for(String name:List.of("arena1","entrance2","arena2","garden1")){
            var entry=new DungeonRoomConfig.Entry("shamaschizm:"+name,tag,1.0);
            rooms.put(new LoadKey(entry,false),load(level,entry,false));
        }
        var input=new WorkerInput(level.getSeed(),net.beamex.shamaschizm.experimental.ExperimentalSettings.get(level).allRelics(),Map.copyOf(rooms),check);
        return ()->{
            WORKER.set(input);PLANNING.set(new Planning());
            try{return plan(null,origin,prepared,true);}
            finally{WORKER.remove();PLANNING.remove();}
        };
    }
    static DungeonBuildQueue.Work deferred(ServerLevel level,Plan plan){
        var build=new PendingBuild(level,plan.origin,plan.layout);build.done.clear();build.initialRandomState=((DungeonRandom)plan.random).checkpoint();build.deferredInitial=true;build.entryFinalized=false;return build;
    }
    private static Plan plan(ServerLevel level,BlockPos origin,Prepared prepared,boolean allowCyanFallback){
        long planStarted=System.nanoTime();
        Random random = new DungeonRandom((WORKER.get()==null?level.getSeed():WORKER.get().seed) ^ origin.asLong());
        List<Placed> layout = new ArrayList<>();
        List<OpenExit> frontier = new ArrayList<>();
        Placed first = placed(prepared.start, origin, Rotation.NONE);
        if (prepared.config.weight(prepared.start.entry, first.box.minY(), null) <= 0) return null;
        if (!untouched(level, first.box)) return null;
        layout.add(first);
        addExits(first, frontier);
        BlockPos reservationCenter = origin.offset(prepared.startExit());
        boolean planned=false;
        try{planned=planProgression(level,layout,frontier,prepared,random,reservationCenter);}
        catch(IllegalArgumentException ex){Shamaschizm.LOGGER.error("Required arena route invalid: {}",ex.toString());}
        if(!planned){
            Prepared fallback=ordinaryFallback(prepared,allowCyanFallback);
            if(fallback!=null){PLANNING.set(new Planning());return plan(level,origin,fallback,false);}
            Shamaschizm.LOGGER.warn("Dungeon progression could not fit within bounded route search; no blocks placed at {}",origin);
            return null;
        }
        Shamaschizm.LOGGER.info("Schizm progression planned: {} total rooms including routes, loops and caps in {} ms",layout.size(),(System.nanoTime()-planStarted)/1_000_000);
        return new Plan(origin,List.copyOf(layout),random);
    }
    /** Two normal branching sections, separated by the one-exit Stylite arena. */
    private static boolean planProgression(ServerLevel level,List<Placed> layout,List<OpenExit> frontier,
            Prepared prepared,Random random,BlockPos center){
        Planning state=PLANNING.get();String tag=prepared.start.entry.tag();
        Room arena1=load(level,new DungeonRoomConfig.Entry("shamaschizm:arena1",tag,1.0),false);
        if(arena1.exits.size()!=1)throw new IllegalArgumentException("arena1 must have one exit");
        List<Room> ending=arenaRoute(level,tag); // entrance2 -> arena2 -> garden1
        for(int stage=0;stage<2;stage++){
            if(!planEarlyBranch(level,layout,frontier,prepared,random,center,new int[]{512}))return false;
            if(!growSection(level,layout,frontier,prepared,random,center,25))return false;
            if(!completeCyanConnections(level,layout,prepared,random,center))return false;
            if(stage==1&&(WORKER.get()==null?net.beamex.shamaschizm.experimental.ExperimentalSettings.get(level).allRelics():WORKER.get().allRelics)){
                tryAllRelics(level,layout,prepared,random,center);
                if(!completeCyanConnections(level,layout,prepared,random,center))return false;
            }
            List<Placed> route=findRoute(level,layout,remainingExits(layout),stage==0?List.of(arena1):ending,prepared,random,center);
            if(route==null)return false;
            Placed last=route.getLast();layout.addAll(route);
            if(!completeCyanConnections(level,layout,prepared,random,center))return false;
            OpenExit next=null;
            if(stage==0){var exits=new ArrayList<OpenExit>();addExits(last,exits);next=exits.getFirst();}
            state.protectedExit=next;
            tryLargeLoop(level,layout,prepared,random,center);
            if(!completeCyanConnections(level,layout,prepared,random,center))return false;
            capRemainingExits(level,layout,prepared,random,center);
            // Old exits can never be reused by later sections, including failed cap placements.
            state.closed.addAll(layout);state.protectedExit=null;
            if(stage==0){state.closed.remove(last);// Include the arena as the new root, but do not count old-section caps/loops.
                state.stageBase=layout.size()-1;frontier.clear();frontier.add(next);}
        }
        return true;
    }
    private static boolean growSection(ServerLevel level,List<Placed> layout,List<OpenExit> frontier,
            Prepared prepared,Random random,BlockPos center,int rooms){
        var failures=new HashMap<OpenExit,Integer>();var tried=new HashMap<OpenExit,List<Room>>();OpenExit last=null;
        while(stageSize(layout)-1<rooms&&!frontier.isEmpty()){
            OpenExit exit=removeRandomExit(frontier,last,random);
            Placed next=chooseRoom(level,exit,layout,prepared,random,center,tried.computeIfAbsent(exit,k->new ArrayList<>()));
            if(next==null){last=exit;if(failures.merge(exit,1,Integer::sum)<FAILED_SEARCHES_PER_EXIT)frontier.add(exit);}
            else{last=null;layout.add(next);addExits(next,frontier);}
        }
        return stageSize(layout)-1>=rooms;
    }
    /** Same lowest-exit/weighted extension search as garden routes, with a finite total budget. */
    private static List<Placed> findRoute(ServerLevel level,List<Placed> layout,List<OpenExit> roots,List<Room> ending,
            Prepared prepared,Random random,BlockPos center){
        int budget=128;
        while(!roots.isEmpty()&&budget>0){
            var branch=new ArrayList<OpenExit>();branch.add(removeLowest(roots));
            var failures=new HashMap<OpenExit,Integer>();var tried=new HashMap<OpenExit,List<Room>>();OpenExit last=null;
            int rootBudget=32;
            while(!branch.isEmpty()&&rootBudget-->0&&budget-->0){
                OpenExit exit=last==null?removeLowest(branch):removeRandomExit(branch,last,random);
                List<Placed> route=planEnding(level,ending,exit,layout,center);if(route!=null)return route;
                Placed next=chooseRoom(level,exit,layout,prepared,random,center,tried.computeIfAbsent(exit,k->new ArrayList<>()));
                if(next!=null){last=null;layout.add(next);addExits(next,branch);}
                else{last=exit;if(failures.merge(exit,1,Integer::sum)<FAILED_SEARCHES_PER_EXIT)branch.add(exit);}
            }
        }
        return null;
    }

    private static void finishRooms(ServerLevel level,List<Placed> selected,List<Placed> layout,Random random,boolean initial){
        for (Placed room : selected) net.beamex.shamaschizm.world.atmosphere.SchizmRooms.record(level,room.box,layout.indexOf(room));
        // Structure placement deliberately skips onPlace and neighbor updates. Correct
        // every generated portal component explicitly without waking redstone.
        orientGeneratedPortals(level, selected);
        // A structure file can contain a used vault, an old-format config, or an
        // interrupted ejection state. Recreate each vault so every generated room
        // starts with empty player history and a valid Schizm-specific config.
        for (Placed room : selected) {
            configureVaults(level, room, layout);
        }
        for(Placed room:selected){
            // Stylite arena1 registration
            if (room.room.name.equals("shamaschizm:arena1") && !room.room.exits.isEmpty()) {
                net.beamex.shamaschizm.stylite.arena.Arena1Zones.get(level).add(
                        level, room.box,
                        room.origin.offset(rotate(room.room.exits.getFirst().local, room.rotation)));
            }
            if(room.room.name.equals("shamaschizm:arena2"))
                net.beamex.shamaschizm.saints.audio.ArenaZones.get(level).add(room.box,room.origin,room.origin,true);
            if(room.room.name.equals("shamaschizm:entrance2") && room.room.entrance!=null && room.room.exits.size()==1)
                net.beamex.shamaschizm.saints.audio.ArenaZones.get(level).add(room.box,
                    room.origin.offset(rotate(room.room.entrance,room.rotation)),
                    room.origin.offset(rotate(room.room.exits.getFirst().local,room.rotation)),false);
        }
        // Do this last: aligned green/red markers can occupy the very same block.
        for (Placed room : selected) {
            for (BlockPos marker : room.room.markers) {
                BlockPos pos = room.origin.offset(rotate(marker, room.rotation));
                // A newer marker must not carve a hole in an older wall or portal.
                if (ownsPosition(layout, room, pos)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET_STRUCTURE_FLAGS);
                }
            }
        }
        // Resolve coloured structure markers only after all rooms have been placed and
        // their overlapping volumes assigned to the older room.
        generateColouredMarkers(level, layout, random, selected);
        for (Placed room : selected) net.beamex.shamaschizm.world.SchizmTrapUpdates.queueRoom(level,room.box);
        for (Placed room : selected) {
            if (!room.room.name.equals("shamaschizm:garden1") && !room.room.name.equals("shamaschizm:arena2") && !room.room.name.equals("shamaschizm:arena1")
                    && room.room.entry.tag().equals(GRAND_ROOM_TAG)
                    && random.nextFloat() < GRAND_RIDER_CHANCE) {
                spawnGrandRoomRider(level, room, random);
            }
        }
        for (Placed room : selected) {
            if (room.room.name.equals("shamaschizm:garden1")) {
                GardenData.get(level).add(room.box);
                GardenZoneEntity zone = GardenZoneRegistration.GARDEN_ZONE.create(
                        level, EntitySpawnReason.STRUCTURE);
                if (zone != null) {
                    zone.configure(room.box);
                    if (!level.addFreshEntity(zone)) {
                        Shamaschizm.LOGGER.warn("Could not create garden audio zone at {}", room.origin);
                    }
                }
            }
        }
        int piles=0;
        for(Placed room:selected) piles+=net.beamex.shamaschizm.bones.BonePileDecoration.decorate(level,room.box,random,p->ownsPosition(layout,room,p));
        if(initial&&piles==0)for(Placed room:selected){
            piles+=net.beamex.shamaschizm.bones.BonePileDecoration.decorate(level,room.box,random,p->ownsPosition(layout,room,p),true);
            if(piles>0)break;
        }
        Shamaschizm.LOGGER.info("Schizm bone decoration: {} piles placed in {} completed rooms",piles,selected.size());

    }

    private static void registerRouteLocks(ServerLevel level,List<Placed> layout){
        for(Placed arena:layout)if(arena.room.name.equals("shamaschizm:arena2")){
            List<OpenExit> exits=new ArrayList<>();addExits(arena,exits);
            for(Placed garden:layout)if(garden.room.name.equals("shamaschizm:garden1")){
                BlockPos doorway=garden.origin.offset(rotate(garden.room.entrance,garden.rotation));
                if(exits.stream().anyMatch(e->e.position.equals(doorway)))
                    net.beamex.shamaschizm.experimental.BossGardenLocks.get(level).add(level,arena.box,garden.box,doorway);
            }
        }
    }
    private static void finishRoute(ServerLevel level,List<Placed> layout){
        registerRouteLocks(level,layout);spawnRouteElves(level,layout);
    }

    /** Breadth-first traversal counts rooms equally, including red-to-red loop links. */
    private static void spawnRouteElves(ServerLevel level, List<Placed> layout) {
        record Door(int room, BlockPos pos, Direction facing) {}
        List<Door> doors = new ArrayList<>();
        for (int i=0;i<layout.size();i++) {
            Placed room=layout.get(i);
            if(room.room.entrance!=null) doors.add(new Door(i,
                    room.origin.offset(rotate(room.room.entrance,room.rotation)),room.rotation.rotate(room.room.entranceFace)));
            List<OpenExit> exits=new ArrayList<>();addExits(room,exits);
            for(OpenExit exit:exits)doors.add(new Door(i,exit.position,exit.outward));
        }
        int[] parent=new int[layout.size()];java.util.Arrays.fill(parent,-1);
        BlockPos[] connection=new BlockPos[layout.size()];
        java.util.ArrayDeque<Integer> queue=new java.util.ArrayDeque<>();queue.add(0);parent[0]=0;
        int garden=-1;
        while(!queue.isEmpty()) {
            int current=queue.removeFirst();
            if(layout.get(current).room.name.equals("shamaschizm:garden1")){garden=current;break;}
            for(Door a:doors)if(a.room==current)for(Door b:doors)
                if(parent[b.room]<0 && a.pos.equals(b.pos) && a.facing==b.facing.getOpposite()) {
                    parent[b.room]=current;connection[b.room]=a.pos;queue.addLast(b.room);
                }
        }
        if(garden<0)return;
        List<Integer> indices=new ArrayList<>();
        for(int i=garden;;i=parent[i]){indices.add(i);if(i==0)break;}
        java.util.Collections.reverse(indices);
        List<BlockPos> points=new ArrayList<>();
        Placed first=layout.get(0);BlockPos start=first.origin;
        for(BlockPos p:BlockPos.betweenClosed(first.box.minX(),first.box.minY(),first.box.minZ(),
                first.box.maxX(),first.box.maxY(),first.box.maxZ()))
            if(level.getBlockState(p).is(ModBlocks.SCHIZM_PORTAL)){start=p.immutable();break;}
        points.add(start);
        List<BoundingBox> boxes=new ArrayList<>();
        for(int index:indices){boxes.add(layout.get(index).box);if(index!=0)points.add(connection[index]);}
        Placed end=layout.get(garden);
        points.add(connection[garden].relative(end.rotation.rotate(Direction.SOUTH),3));
        net.beamex.shamaschizm.elf.ElfRoutes.spawn(level,points,boxes);
    }

    private static void orientGeneratedPortals(ServerLevel level, List<Placed> layout) {
        for (Placed room : layout) {
            BoundingBox box = room.box;
            for (BlockPos pos : BlockPos.betweenClosed(
                    box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (level.getBlockState(pos).is(ModBlocks.SCHIZM_PORTAL)) {
                    SchizmPortalBlock.reorientConnected(level, pos);
                }
            }
        }
    }

    private static void spawnGrandRoomRider(ServerLevel level, Placed room, Random random) {
        EntityType<? extends Mob> mountType = random.nextBoolean()
                ? EntityTypes.CAMEL_HUSK
                : EntityTypes.ZOMBIE_HORSE;
        BlockPos spawnPos = findGrandRoomSpawn(level, room, mountType);
        if (spawnPos == null) {
            Shamaschizm.LOGGER.warn("Grand-room rider skipped: no suitable open floor in {} at {}",
                    room.room.name, room.origin);
            return;
        }

        Mob mount = mountType.create(level, EntitySpawnReason.STRUCTURE);
        Zombie rider = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.STRUCTURE);
        if (mount == null || rider == null) {
            Shamaschizm.LOGGER.warn("Grand-room rider skipped: entity creation failed in {}",
                    room.room.name);
            return;
        }

        float yaw = random.nextInt(4) * 90.0F;
        double x = spawnPos.getX() + 0.5D;
        double y = spawnPos.getY();
        double z = spawnPos.getZ() + 0.5D;
        mount.snapTo(x, y, z, yaw, 0.0F);
        rider.snapTo(x, y, z, yaw, 0.0F);
        mount.finalizeSpawn(level, level.getCurrentDifficultyAt(spawnPos),
                EntitySpawnReason.STRUCTURE, null);
        rider.finalizeSpawn(level, level.getCurrentDifficultyAt(spawnPos),
                EntitySpawnReason.STRUCTURE, null);
        rider.setBaby(false);

        mount.setPersistenceRequired();
        rider.setPersistenceRequired();
        equipGrandRoomRider(level, rider);
        rider.addEffect(new MobEffectInstance(MobEffects.STRENGTH, -1, 0, false, false));
        rider.startRiding(mount, true, false);

        if (!level.tryAddFreshEntityWithPassengers(mount)) {
            Shamaschizm.LOGGER.warn("Grand-room rider could not be added in {} at {}",
                    room.room.name, spawnPos);
        }
    }

    private static void equipGrandRoomRider(ServerLevel level, Zombie rider) {
        RandomSource random = rider.getRandom();
        ItemStack helmet = veryDamagedAncientArmor(EquipmentSlot.HEAD, random);
        HolderLookup.RegistryLookup<Enchantment> enchantments = level.registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT);
        helmet.enchant(enchantments.getOrThrow(Enchantments.FIRE_PROTECTION), 7);
        helmet.enchant(enchantments.getOrThrow(Enchantments.THORNS), 2);

        rider.setItemSlot(EquipmentSlot.HEAD, helmet);
        rider.setItemSlot(EquipmentSlot.CHEST,
                veryDamagedAncientArmor(EquipmentSlot.CHEST, random));
        rider.setItemSlot(EquipmentSlot.LEGS,
                veryDamagedAncientArmor(EquipmentSlot.LEGS, random));
        rider.setItemSlot(EquipmentSlot.FEET,
                veryDamagedAncientArmor(EquipmentSlot.FEET, random));
        rider.setItemSlot(EquipmentSlot.MAINHAND,
                veryDamaged(new ItemStack(Items.NETHERITE_SPEAR), random));
        rider.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
    }

    private static ItemStack veryDamagedAncientArmor(EquipmentSlot slot, RandomSource random) {
        ItemStack stack = new ItemStack(switch (slot) {
            case HEAD -> Items.NETHERITE_HELMET;
            case CHEST -> Items.NETHERITE_CHESTPLATE;
            case LEGS -> Items.NETHERITE_LEGGINGS;
            case FEET -> Items.NETHERITE_BOOTS;
            default -> throw new IllegalArgumentException("Not an armor slot: " + slot);
        });
        stack.set(ModDataComponents.RAISED_ENCHANT_CAP, true);
        stack.set(ModDataComponents.ANCIENT_APPEARANCE, true);
        int remaining = 10 + random.nextInt(11);
        stack.setDamageValue(stack.getMaxDamage() - remaining);
        return stack;
    }

    /** Leaves only 2–5 percent durability, but never creates an already-broken item. */
    private static ItemStack veryDamaged(ItemStack stack, RandomSource random) {
        int remaining = Math.max(1,
                Math.round(stack.getMaxDamage() * (0.02F + random.nextFloat() * 0.03F)));
        stack.setDamageValue(stack.getMaxDamage() - remaining);
        return stack;
    }

    private static BlockPos findGrandRoomSpawn(ServerLevel level, Placed room,
                                                EntityType<? extends Mob> mountType) {
        BoundingBox box = room.box;
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        double centerX = (box.minX() + box.maxX()) * 0.5D;
        double centerZ = (box.minZ() + box.maxZ()) * 0.5D;

        // Five clear blocks accommodate both the camel husk and its mounted zombie.
        for (int y = box.minY() + 1; y <= box.maxY() - 4; y++) {
            for (int x = box.minX() + 1; x <= box.maxX() - 1; x++) {
                for (int z = box.minZ() + 1; z <= box.maxZ() - 1; z++) {
                    BlockPos candidate = new BlockPos(x, y, z);
                    BlockPos floor = candidate.below();
                    if (!level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) continue;

                    boolean clear = true;
                    for (int above = 0; above < 5; above++) {
                        BlockPos occupied = candidate.above(above);
                        if (!level.getBlockState(occupied).getCollisionShape(level, occupied).isEmpty()
                                || !level.getFluidState(occupied).isEmpty()) {
                            clear = false;
                            break;
                        }
                    }
                    if (!clear || !level.noCollision(mountType.getSpawnAABB(
                            x + 0.5D, y, z + 0.5D))) continue;

                    double deltaX = x + 0.5D - centerX;
                    double deltaZ = z + 0.5D - centerZ;
                    double score = deltaX * deltaX + deltaZ * deltaZ
                            + (y - box.minY()) * 0.01D;
                    if (score < bestScore) {
                        best = candidate;
                        bestScore = score;
                    }
                }
            }
        }
        return best;
    }

    private static Prepared ordinaryFallback(Prepared prepared, boolean allowed) {
        if (!allowed || prepared.start.cyan != null) return null;
        List<Room> ordinary = prepared.choices.stream().filter(room -> room.cyan == null).toList();
        if (ordinary.isEmpty() || ordinary.size() == prepared.choices.size()) return null;
        return new Prepared(prepared.config, prepared.start, ordinary);
    }

    /** Optional bounded pass, before garden/loop caps seal the available entrances. */
    private static void tryAllRelics(ServerLevel level, List<Placed> layout,
                                     Prepared prepared, Random random, BlockPos center) {
        List<Room> missing = new ArrayList<>(prepared.choices.stream()
                .filter(room -> "relic".equals(room.entry.tag())).toList());
        Collections.shuffle(missing, random);
        int[] budget = {8192};
        boolean progress;
        do {
            progress = false;
            for (var iterator = missing.iterator(); iterator.hasNext() && budget[0] > 0;) {
                Room room = iterator.next();
                if (layout.stream().anyMatch(p -> p.room.name.equals(room.name))) {
                    iterator.remove();
                    continue;
                }
                List<OpenExit> exits = remainingExits(layout);
                Collections.shuffle(exits, random);
                for (OpenExit exit : exits) {
                    if (--budget[0] < 0) break;
                    Placed candidate = attach(room, exit);
                    if (candidate == null || prepared.config.weight(room.entry, candidate.box.minY(),
                            exit.parent.room.entry.tag()) <= 0
                            || !available(level, candidate, exit, layout, center)) continue;
                    List<Placed> trial = new ArrayList<>(layout);
                    trial.add(candidate);
                    // Resolve mandatory cyan partners transactionally. Never ruin an otherwise valid dungeon.
                    int cyanBudget = Math.min(256, budget[0]);
                    int[] remaining = {cyanBudget};
                    boolean paired = completeCyanConnections(level, trial, prepared, random, center, remaining);
                    budget[0] -= cyanBudget - Math.max(0, remaining[0]);
                    if (!paired) continue;
                    layout.clear();
                    layout.addAll(trial);
                    iterator.remove();
                    progress = true;
                    break;
                }
            }
            // A newly added room may expose an entrance suitable for an earlier skipped relic.
        } while (progress && !missing.isEmpty() && budget[0] > 0);
        long skipped = missing.stream().filter(room -> layout.stream()
                .noneMatch(p -> p.room.name.equals(room.name))).count();
        if (skipped > 0) Shamaschizm.LOGGER.info("All-relic pass skipped {} room(s): no fitting connection, height rule, or bounded search exhausted", skipped);
    }

    private static boolean completeCyanConnections(ServerLevel level, List<Placed> layout,
                                                    Prepared prepared, Random random, BlockPos center) {
        return completeCyanConnections(level, layout, prepared, random, center, new int[] {256});
    }

    /** Required ports may not be capped or silently abandoned. Backtrack before placing any blocks. */
    private static boolean completeCyanConnections(ServerLevel level, List<Placed> layout,
                                                    Prepared prepared, Random random, BlockPos center, int[] budget) {
        OpenExit exit = remainingExits(layout).stream().filter(port -> port.cyan).findFirst().orElse(null);
        if (exit == null) return true;
        if (budget[0] <= 0) return false;
        List<Placed> candidates = new ArrayList<>();
        List<Double> weights = new ArrayList<>();
        for (Room room : prepared.choices) {
            if (relicAlreadyPlaced(room, layout)) continue;
            if (room.name.equals("shamaschizm:garden1")) continue;
            Placed candidate = attach(room, exit);
            if (candidate == null) continue;
            // Count candidate evaluations too: failed fits used to consume no budget.
            if (budget[0]-- <= 0) break;
            double weight = prepared.config.weight(room.entry, candidate.box.minY(), exit.parent.room.entry.tag());
            if (weight > 0 && available(level, candidate, exit, layout, center)) {
                candidates.add(candidate); weights.add(weight);
            }
        }
        while (!candidates.isEmpty() && budget[0]-- > 0) {
            int selected = DungeonRoomConfig.chooseIndex(weights, random);
            if (selected < 0) break;
            Placed candidate = candidates.remove(selected); weights.remove(selected);
            layout.add(candidate);
            if (completeCyanConnections(level, layout, prepared, random, center, budget)) return true;
            layout.removeLast();
        }
        return false;
    }

    private static Room throughCyan(Room room) {
        if (room.cyan == null) return null;
        List<Exit> exits = new ArrayList<>();
        for (Exit exit : room.exits) if (!exit.cyan) exits.add(exit);
        if (room.entrance != null) exits.add(new Exit(room.entrance, room.entranceFace));
        return new Room(room.entry, room.name, room.template, room.cyan, List.copyOf(exits),
                room.markers, room.vaults, room.serpentMarkers, room.illusionistMarkers,
                room.limeMarkers, room.portals, room.cyan, Direction.WEST);
    }

    private static Placed attach(Room room, OpenExit exit) {
        if (exit.cyan) room = throughCyan(room);
        if (room == null || room.entrance == null) return null;
        for (Rotation rotation : Rotation.values()) {
            if (rotation.rotate(room.entranceFace) == exit.outward.getOpposite()) {
                return placed(room, exit.position.subtract(rotate(room.entrance, rotation)), rotation);
            }
        }
        throw new IllegalStateException("Exit must face horizontally");
    }

    private static boolean available(ServerLevel level, Placed candidate, OpenExit exit,
                                     List<Placed> layout, BlockPos center) {
        if (candidate == null) return false;
        BoundingBox b = candidate.box;
        // The teleporter uses this same reservation radius to separate dungeons.
        return b.minX() >= (long) center.getX() - RESERVATION_RADIUS
                && b.maxX() <= (long) center.getX() + RESERVATION_RADIUS
                && b.minZ() >= (long) center.getZ() - RESERVATION_RADIUS
                && b.maxZ() <= (long) center.getZ() + RESERVATION_RADIUS
                && fits(candidate, exit, layout) && untouched(level, b);
    }

    private static Placed chooseRoom(ServerLevel level, OpenExit exit, List<Placed> layout,
                                     Prepared prepared, Random random, BlockPos center,
                                     List<Room> tried) {
        return chooseRoom(level, exit, layout, prepared, random, center, tried, false);
    }

    private static Placed chooseRoom(ServerLevel level, OpenExit exit, List<Placed> layout,
                                     Prepared prepared, Random random, BlockPos center,
                                     List<Room> tried, boolean deadEndOnly) {
        List<Placed> candidates = new ArrayList<>();
        List<Double> weights = new ArrayList<>();
        for (Room room : prepared.choices) {
            if (relicAlreadyPlaced(room, layout)) continue;
            if (room.name.equals("shamaschizm:garden1")) continue;
            Placed candidate = attach(room, exit);
            if (candidate == null) continue;
            if (deadEndOnly) {
                if (!candidate.room.exits.isEmpty()) continue;
            } else if (stageSize(layout) - 1 < FIRST_ROOMS_WITH_EXITS && candidate.room.exits.isEmpty()) continue;
            double weight = prepared.config.weight(room.entry, candidate.box.minY(), exit.parent.room.entry.tag());
            if (weight > 0) {
                candidates.add(candidate);
                weights.add(weight);
            }
        }
        // Try different templates at this exit before allowing repeats.
        if (!candidates.isEmpty() && candidates.stream().allMatch(candidate -> tried.contains(candidate.room))) {
            tried.clear();
        }
        for (int i = candidates.size() - 1; i >= 0; i--) {
            if (tried.contains(candidates.get(i).room)) {
                candidates.remove(i);
                weights.remove(i);
            }
        }
        int index = DungeonRoomConfig.chooseIndex(weights, random);
        if (index < 0) return null;
        Placed candidate = candidates.get(index);
        tried.add(candidate.room);
        return available(level, candidate, exit, layout, center) ? candidate : null;
    }

    /** After a failure, uniformly choose any OTHER available connection first. */
    private static OpenExit removeRandomExit(List<OpenExit> exits, OpenExit avoid, Random random) {
        List<Integer> cyan = new ArrayList<>();
        for (int i = 0; i < exits.size(); i++) if (exits.get(i).cyan) cyan.add(i);
        if (!cyan.isEmpty()) return exits.remove((int)cyan.get(random.nextInt(cyan.size())));
        int excluded = avoid == null ? -1 : exits.indexOf(avoid);
        if (excluded < 0 || exits.size() == 1) return exits.remove(random.nextInt(exits.size()));
        int selected = random.nextInt(exits.size() - 1);
        if (selected >= excluded) selected++;
        return exits.remove(selected);
    }

    private static OpenExit removeLowest(List<OpenExit> exits) {
        int lowest = 0;
        for (int i = 1; i < exits.size(); i++) {
            if (exits.get(i).position.getY() < exits.get(lowest).position.getY()) lowest = i;
        }
        return exits.remove(lowest);
    }

    private static List<Room> arena1Route(ServerLevel level, String tag) {
        List<Room> route = new ArrayList<>();
        for (String name : List.of("arena1", "garden1")) {
            route.add(load(level,
                    new DungeonRoomConfig.Entry("shamaschizm:" + name, tag, 1.0),
                    false));
        }
        if (route.getFirst().exits.size() != 1) {
            throw new IllegalArgumentException(
                    "arena1 must have exactly one red-wool exit");
        }
        return route;
    }

    public static String validateArena1Route(ServerLevel level) {
        try {
            arena1Route(level, "normal");
            return null;
        } catch (Exception exception) {
            return exception.getMessage() == null
                    ? exception.toString()
                    : exception.getMessage();
        }
    }

    private static List<Room> arenaRoute(ServerLevel level,String tag){
        List<Room> route=new ArrayList<>();
        for(String name:List.of("entrance2","arena2","garden1"))route.add(load(level,new DungeonRoomConfig.Entry("shamaschizm:"+name,tag,1.0),false));
        for(int i=0;i<2;i++)if(route.get(i).exits.size()!=1)
            throw new IllegalArgumentException(route.get(i).name+" must have exactly one red-wool exit for the experimental linear route");
        return route;
    }
    public static String validateArenaRoute(ServerLevel level){
        try{arenaRoute(level,"normal");return null;}
        catch(Exception exception){return exception.getMessage()==null?exception.toString():exception.getMessage();}
    }
    private static List<Placed> planEnding(ServerLevel level,List<Room> ending,OpenExit root,List<Placed> layout,BlockPos center){
        List<Placed> proposed=new ArrayList<>(),trial=new ArrayList<>(layout);OpenExit exit=root;
        for(int i=0;i<ending.size();i++){
            Placed next=attach(ending.get(i),exit);
            if(!available(level,next,exit,trial,center))return null;
            proposed.add(next);trial.add(next);
            if(i+1<ending.size()){
                List<OpenExit> following=new ArrayList<>();addExits(next,following);
                if(following.size()!=1)return null;
                exit=following.get(0);
            }
        }
        return proposed;
    }

    private static void tryGarden(ServerLevel level, List<Placed> layout, List<OpenExit> roots,
                                  Prepared prepared, Random random, BlockPos center) {
        List<Room> ending;
        try {
            // Plan the whole optional route before committing any part of it.
            ending = net.beamex.shamaschizm.stylite.arena.Arena1Settings.get(level).enabled()
                    ? arena1Route(level,prepared.start.entry.tag())
                    : net.beamex.shamaschizm.experimental.ExperimentalSettings.get(level).arenaGarden()
                    ? arenaRoute(level,prepared.start.entry.tag())
                    : List.of(load(level,new DungeonRoomConfig.Entry("shamaschizm:garden1",prepared.start.entry.tag(),1.0),false));
        } catch (Exception exception) {
            Shamaschizm.LOGGER.error("Garden skipped: {}", exception.toString());
            return;
        }
        while (!roots.isEmpty()) {
            List<OpenExit> branch = new ArrayList<>();
            branch.add(removeLowest(roots));
            Map<OpenExit, Integer> failures = new HashMap<>();
            Map<OpenExit, List<Room>> triedRooms = new HashMap<>();
            OpenExit lastFailedExit = null;
            while (!branch.isEmpty()) {
                OpenExit exit = lastFailedExit == null ? removeLowest(branch)
                        : removeRandomExit(branch, lastFailedExit, random);
                List<Placed> route=planEnding(level,ending,exit,layout,center);
                if (route!=null) {
                    layout.addAll(route);
                    Shamaschizm.LOGGER.info("Garden route planned: {}",route.stream().map(p->p.room.name).toList());
                    tryLargeLoop(level, layout, prepared, random, center);
                    capRemainingExits(level, layout, prepared, random, center);
                    return;
                }
                Placed next = chooseRoom(level, exit, layout, prepared, random, center,
                        triedRooms.computeIfAbsent(exit, key -> new ArrayList<>()));
                if (next != null) {
                    lastFailedExit = null;
                    failures.remove(exit);
                    triedRooms.remove(exit);
                    layout.add(next);
                    addExits(next, branch);
                } else {
                    lastFailedExit = exit;
                    if (failures.merge(exit, 1, Integer::sum) < FAILED_SEARCHES_PER_EXIT) {
                        branch.add(exit);
                    } else {
                        failures.remove(exit);
                        triedRooms.remove(exit);
                    }
                }
            }
        }
        // No arbitrary room-count cutoff: every branch ends at dead ends or spatial limits.
        Shamaschizm.LOGGER.info("All available garden exits exhausted; retaining dungeon without garden");
    }

    private record Connection(BlockPos position, Direction outward, boolean cyan) {}

    private record ExitPair(OpenExit start, OpenExit target, long distanceSquared) {}

    private record LoopHalf(List<Placed> rooms, OpenExit frontier, double priority) {}

    private record LoopPlan(List<Placed> rooms, OpenExit start, OpenExit target) {}

    private static final class LoopSelection {
        private List<LoopPlan> best = List.of();
        private int visited;
    }

    /** Reconstructs unused exits, including connections exhausted during garden search. */
    private static List<OpenExit> remainingExits(List<Placed> layout) {
        Set<Connection> used = new HashSet<>();
        List<OpenExit> open = new ArrayList<>();
        for (Placed room : layout) {
            addExits(room, open);
            if (room.room.entrance != null) {
                used.add(new Connection(room.origin.offset(rotate(room.room.entrance, room.rotation)),
                        room.rotation.rotate(room.room.entranceFace).getOpposite(), room.room.entranceFace == Direction.WEST));
            }
        }
        open.removeIf(exit -> used.contains(new Connection(exit.position, exit.outward, exit.cyan)));

        // A loop finishes by overlaying two red exit markers with opposing
        // outward directions. Treat both sides as used just like a normal
        // red-to-green room connection.
        Set<Connection> seen = new HashSet<>();
        Set<Connection> joined = new HashSet<>();
        for (OpenExit exit : open) {
            Connection connection = new Connection(exit.position, exit.outward, exit.cyan);
            Connection opposite = new Connection(exit.position, exit.outward.getOpposite(), exit.cyan);
            if (seen.contains(opposite)) {
                joined.add(connection);
                joined.add(opposite);
            } else {
                seen.add(connection);
            }
        }
        open.removeIf(exit -> joined.contains(new Connection(exit.position, exit.outward, exit.cyan)));
        Planning planning=PLANNING.get();
        if(planning!=null)open.removeIf(exit->planning.closed.contains(exit.parent)||exit.equals(planning.protectedExit));
        return open;
    }

    /** Finds loop candidates from both ends, then commits the best compatible set. */
    private static void tryLargeLoop(ServerLevel level, List<Placed> layout,
                                     Prepared prepared, Random random, BlockPos center) {
        List<OpenExit> open = remainingExits(layout);
        if (open.size() < 2) {
            Shamaschizm.LOGGER.info("Loop skipped: fewer than two unused exits remain");
            return;
        }

        List<ExitPair> pairs = loopPairs(open);
        Collections.shuffle(pairs, random);
        pairs.sort(Comparator
                .comparingInt((ExitPair pair) -> pair.start.parent == pair.target.parent ? 1 : 0)
                .thenComparingLong(ExitPair::distanceSquared));

        List<LoopPlan> candidates = new ArrayList<>();
        int pairAttempts = Math.min(MAX_LOOP_PAIR_ATTEMPTS, pairs.size());
        for (int index = 0; index < pairAttempts
                && candidates.size() < MAX_LOOP_CANDIDATES; index++) {
            ExitPair pair = pairs.get(index);
            candidates.addAll(findLoopPlans(level, layout, pair, prepared, random, center,
                    Math.min(MAX_LOOP_CANDIDATES_PER_PAIR,
                            MAX_LOOP_CANDIDATES - candidates.size())));
        }

        if (candidates.isEmpty()) {
            Shamaschizm.LOGGER.info(
                    "No bidirectional dungeon loop found after testing {} exit pairs",
                    pairAttempts);
            return;
        }

        // Examine low-conflict plans first, while preferring larger loops when
        // two plans block the same number of alternatives.
        // Sorting temporarily moves/duplicates entries in the backing array.
        // Never derive comparator keys by scanning that same mutable list.
        Map<LoopPlan, Integer> conflicts = new java.util.IdentityHashMap<>();
        for (LoopPlan plan : candidates) {
            conflicts.put(plan, conflictCount(plan, candidates));
        }
        candidates.sort(Comparator
                .comparingInt((LoopPlan plan) -> conflicts.get(plan))
                .thenComparing(Comparator.comparingInt(
                        (LoopPlan plan) -> plan.rooms.size()).reversed()));
        LoopSelection selection = new LoopSelection();
        selectCompatibleLoops(candidates, 0, new ArrayList<>(), selection);
        for (LoopPlan plan : selection.best) {
            layout.addAll(plan.rooms);
            Shamaschizm.LOGGER.info(
                    "Bidirectional dungeon loop committed between {} and {} using {} rooms",
                    plan.start.position, plan.target.position, plan.rooms.size());
        }
        Shamaschizm.LOGGER.info(
                "Dungeon loop pass selected {} compatible loop(s) from {} candidates ({} selection nodes)",
                selection.best.size(), candidates.size(), selection.visited);
    }

    private static List<ExitPair> loopPairs(List<OpenExit> open) {
        List<ExitPair> pairs = new ArrayList<>();
        long horizontalReach = (long) MAX_LOOP_ROOMS * MAX_ROOM_WIDTH;
        long verticalReach = (long) MAX_LOOP_ROOMS * MAX_ROOM_HEIGHT;
        for (int first = 0; first < open.size() - 1; first++) {
            for (int second = first + 1; second < open.size(); second++) {
                OpenExit a = open.get(first);
                OpenExit b = open.get(second);
                long dx = Math.abs((long) a.position.getX() - b.position.getX());
                long dy = Math.abs((long) a.position.getY() - b.position.getY());
                long dz = Math.abs((long) a.position.getZ() - b.position.getZ());
                if (dx > horizontalReach || dz > horizontalReach || dy > verticalReach) continue;
                long distanceSquared = dx * dx + dy * dy + dz * dz;
                pairs.add(new ExitPair(a, b, distanceSquared));
            }
        }
        return pairs;
    }

    private static List<LoopPlan> findLoopPlans(
            ServerLevel level, List<Placed> layout, ExitPair pair,
            Prepared prepared, Random random, BlockPos center, int limit) {
        int firstDepth = MAX_LOOP_ROOMS / 2;
        int secondDepth = MAX_LOOP_ROOMS - firstDepth;
        List<LoopHalf> first = buildLoopHalves(
                layout, pair.start, pair.target, prepared, random, center, firstDepth);
        List<LoopHalf> second = buildLoopHalves(
                layout, pair.target, pair.start, prepared, random, center, secondDepth);

        Map<Connection, List<LoopHalf>> secondByFrontier = new HashMap<>();
        for (LoopHalf half : second) {
            secondByFrontier.computeIfAbsent(connection(half.frontier), key -> new ArrayList<>())
                    .add(half);
        }

        List<LoopPlan> result = new ArrayList<>();
        for (LoopHalf left : first) {
            Connection wanted = new Connection(
                    left.frontier.position, left.frontier.outward.getOpposite(), left.frontier.cyan);
            for (LoopHalf right : secondByFrontier.getOrDefault(wanted, List.of())) {
                int roomCount = left.rooms.size() + right.rooms.size();
                if (roomCount == 0 || roomCount > MAX_LOOP_ROOMS
                        || !halvesCompatible(left, right)) continue;
                List<Placed> rooms = new ArrayList<>(left.rooms);
                rooms.addAll(right.rooms);
                if (!pathUntouched(level, rooms)) continue;
                result.add(new LoopPlan(List.copyOf(rooms), pair.start, pair.target));
                if (result.size() >= limit) return result;
            }
        }
        return result;
    }

    private static List<LoopHalf> buildLoopHalves(
            List<Placed> layout, OpenExit root, OpenExit oppositeRoot,
            Prepared prepared, Random random, BlockPos center, int maxDepth) {
        LoopHalf initial = new LoopHalf(List.of(), root,
                squaredDistance(root.position, oppositeRoot.position));
        List<LoopHalf> all = new ArrayList<>();
        all.add(initial);
        List<LoopHalf> layer = List.of(initial);
        int retainedNodes = 1;

        for (int depth = 1; depth <= maxDepth
                && !layer.isEmpty()
                && retainedNodes < MAX_LOOP_SEARCH_NODES_PER_PAIR; depth++) {
            Map<Connection, List<LoopHalf>> nextByFrontier = new HashMap<>();
            for (LoopHalf state : layer) {
                List<Placed> occupied = new ArrayList<>(layout);
                occupied.addAll(state.rooms);
                for (Room room : prepared.choices) {
                    if (relicAlreadyPlaced(room, occupied)) continue;
                    if (room.name.equals("shamaschizm:garden1")) continue;
                    Placed candidate = attach(room, state.frontier);
                    if (candidate == null || candidate.room.exits.isEmpty()) continue;
                    double weight = prepared.config.weight(room.entry, candidate.box.minY(),
                            state.frontier.parent.room.entry.tag());
                    if (weight <= 0.0D) continue;

                    List<OpenExit> exits = new ArrayList<>();
                    addExits(candidate, exits);
                    List<OpenExit> closing = exits.stream()
                            .filter(exit -> closes(exit, oppositeRoot)).toList();
                    if (!closing.isEmpty()) {
                        if (!geometricallyAvailableForClosure(candidate, state.frontier,
                                oppositeRoot, occupied, center)) continue;
                        exits = closing;
                    } else if (!geometricallyAvailable(
                            candidate, state.frontier, occupied, center)) {
                        continue;
                    }

                    List<Placed> rooms = new ArrayList<>(state.rooms);
                    rooms.add(candidate);
                    for (OpenExit exit : exits) {
                        double priority = squaredDistance(
                                exit.position, oppositeRoot.position) / Math.max(0.001D, weight);
                        retainHalf(nextByFrontier, new LoopHalf(
                                List.copyOf(rooms), exit, priority));
                    }
                }
            }

            List<LoopHalf> next = new ArrayList<>();
            for (List<LoopHalf> alternatives : nextByFrontier.values()) {
                next.addAll(alternatives);
            }
            Collections.shuffle(next, random);
            next.sort(Comparator.comparingDouble(LoopHalf::priority));
            if (next.size() > MAX_LOOP_BEAM_WIDTH) {
                next = new ArrayList<>(next.subList(0, MAX_LOOP_BEAM_WIDTH));
            }
            int remaining = MAX_LOOP_SEARCH_NODES_PER_PAIR - retainedNodes;
            if (next.size() > remaining) next = new ArrayList<>(next.subList(0, remaining));
            retainedNodes += next.size();
            all.addAll(next);
            layer = next;
        }
        return all;
    }

    private static void retainHalf(Map<Connection, List<LoopHalf>> states, LoopHalf candidate) {
        List<LoopHalf> alternatives = states.computeIfAbsent(
                connection(candidate.frontier), key -> new ArrayList<>());
        alternatives.add(candidate);
        alternatives.sort(Comparator.comparingDouble(LoopHalf::priority));
        if (alternatives.size() > MAX_LOOP_PATHS_PER_FRONTIER) {
            alternatives.removeLast();
        }
    }

    private static Connection connection(OpenExit exit) {
        return new Connection(exit.position, exit.outward, exit.cyan);
    }

    private static boolean halvesCompatible(LoopHalf first, LoopHalf second) {
        if (relicsOverlap(first.rooms, second.rooms)) return false;
        // The root itself is retained as a zero-room half so the other side can
        // legitimately complete the whole connection. There can be no
        // cross-half room collision when either side contains no rooms.
        if (first.rooms.isEmpty() || second.rooms.isEmpty()) return true;
        for (Placed left : first.rooms) {
            for (Placed right : second.rooms) {
                if (!left.box.intersects(right.box)) continue;
                boolean finalRooms = left == first.rooms.getLast()
                        && right == second.rooms.getLast();
                if (!finalRooms || !sharesConnectionWall(
                        left.box, right.box, first.frontier)) return false;
            }
        }
        return true;
    }

    private static int conflictCount(LoopPlan plan, List<LoopPlan> candidates) {
        int conflicts = 0;
        for (LoopPlan other : candidates) {
            if (plan != other && !plansCompatible(plan, other)) conflicts++;
        }
        return conflicts;
    }

    private static void selectCompatibleLoops(List<LoopPlan> candidates, int index,
                                              List<LoopPlan> selected,
                                              LoopSelection result) {
        if (++result.visited > MAX_LOOP_SELECTION_NODES) return;
        if (betterSelection(selected, result.best)) result.best = List.copyOf(selected);
        if (selected.size() >= MAX_SUCCESSFUL_LOOPS || index >= candidates.size()
                || selected.size() + candidates.size() - index < result.best.size()) return;

        LoopPlan candidate = candidates.get(index);
        if (selected.stream().allMatch(existing -> plansCompatible(existing, candidate))) {
            selected.add(candidate);
            selectCompatibleLoops(candidates, index + 1, selected, result);
            selected.removeLast();
        }
        selectCompatibleLoops(candidates, index + 1, selected, result);
    }

    private static boolean betterSelection(List<LoopPlan> candidate, List<LoopPlan> current) {
        if (candidate.size() != current.size()) return candidate.size() > current.size();
        return candidate.stream().mapToInt(plan -> plan.rooms.size()).sum()
                > current.stream().mapToInt(plan -> plan.rooms.size()).sum();
    }

    private static boolean plansCompatible(LoopPlan first, LoopPlan second) {
        if (relicsOverlap(first.rooms, second.rooms)) return false;
        if (sameExit(first.start, second.start) || sameExit(first.start, second.target)
                || sameExit(first.target, second.start) || sameExit(first.target, second.target)) {
            return false;
        }
        for (Placed firstRoom : first.rooms) {
            for (Placed secondRoom : second.rooms) {
                if (firstRoom.box.intersects(secondRoom.box)) return false;
            }
        }
        return true;
    }

    private static boolean sameExit(OpenExit first, OpenExit second) {
        return first.position.equals(second.position) && first.outward == second.outward && first.cyan == second.cyan;
    }

    private static boolean closes(OpenExit exit, OpenExit target) {
        return exit.cyan == target.cyan && exit.position.equals(target.position)
                && exit.outward == target.outward.getOpposite();
    }

    private static boolean withinLoopReach(BlockPos from, BlockPos to, int roomsRemaining) {
        long horizontalReach = (long) roomsRemaining * MAX_ROOM_WIDTH;
        long verticalReach = (long) roomsRemaining * MAX_ROOM_HEIGHT;
        return Math.abs((long) from.getX() - to.getX()) <= horizontalReach
                && Math.abs((long) from.getZ() - to.getZ()) <= horizontalReach
                && Math.abs((long) from.getY() - to.getY()) <= verticalReach;
    }

    private static long squaredDistance(BlockPos first, BlockPos second) {
        long dx = (long) first.getX() - second.getX();
        long dy = (long) first.getY() - second.getY();
        long dz = (long) first.getZ() - second.getZ();
        return dx * dx + dy * dy + dz * dz;
    }

    /** Fast geometry-only test used while exploring speculative loop branches. */
    private static boolean geometricallyAvailable(Placed candidate, OpenExit connection,
                                                  List<Placed> layout, BlockPos center) {
        return insideReservation(candidate.box, center) && fits(candidate, connection, layout);
    }

    /** Allows the final room to share one wall with each end of the loop. */
    private static boolean geometricallyAvailableForClosure(
            Placed candidate, OpenExit connection, OpenExit target,
            List<Placed> layout, BlockPos center) {
        if (relicAlreadyPlaced(candidate.room, layout)) return false;
        if (!insideReservation(candidate.box, center)) return false;
        for (Placed other : layout) {
            if (!candidate.box.intersects(other.box)) continue;
            boolean allowed = other == connection.parent
                    && sharesConnectionWall(candidate.box, other.box, connection);
            allowed |= other == target.parent
                    && sharesConnectionWall(candidate.box, other.box, target);
            if (!allowed) return false;
        }
        return true;
    }

    private static boolean insideReservation(BoundingBox box, BlockPos center) {
        return box.minX() >= (long) center.getX() - RESERVATION_RADIUS
                && box.maxX() <= (long) center.getX() + RESERVATION_RADIUS
                && box.minZ() >= (long) center.getZ() - RESERVATION_RADIUS
                && box.maxZ() <= (long) center.getZ() + RESERVATION_RADIUS;
    }

    private static boolean sharesConnectionWall(BoundingBox first, BoundingBox second,
                                                OpenExit connection) {
        int coordinate = connection.outward.getAxis() == Direction.Axis.X
                ? connection.position.getX() : connection.position.getZ();
        int low = connection.outward.getAxis() == Direction.Axis.X
                ? Math.max(first.minX(), second.minX()) : Math.max(first.minZ(), second.minZ());
        int high = connection.outward.getAxis() == Direction.Axis.X
                ? Math.min(first.maxX(), second.maxX()) : Math.min(first.maxZ(), second.maxZ());
        return low == coordinate && high == coordinate;
    }

    private static boolean pathUntouched(ServerLevel level, List<Placed> path) {
        for (Placed room : path) {
            if (!untouched(level, room.box)) return false;
        }
        return true;
    }

    /** Runs after the optional loop search; endpoint rooms are extra to the room target. */
    private static void capRemainingExits(ServerLevel level, List<Placed> layout,
                                          Prepared prepared, Random random, BlockPos center) {
        List<OpenExit> pending = remainingExits(layout);
        Map<OpenExit, Integer> failures = new HashMap<>();
        Map<OpenExit, List<Room>> tried = new HashMap<>();
        OpenExit lastFailed = null;
        while (!pending.isEmpty()) {
            OpenExit exit = removeRandomExit(pending, lastFailed, random);
            Placed cap = chooseRoom(level, exit, layout, prepared, random, center,
                    tried.computeIfAbsent(exit, key -> new ArrayList<>()), true);
            if (cap != null) {
                layout.add(cap);
                failures.remove(exit);
                tried.remove(exit);
                lastFailed = null;
                // Cap rooms have no exits, so never extend this work list.
            } else {
                lastFailed = exit;
                if (failures.merge(exit, 1, Integer::sum) < DEAD_END_ATTEMPTS_PER_EXIT) {
                    pending.add(exit);
                } else {
                    failures.remove(exit);
                    tried.remove(exit);
                }
            }
        }
    }

    /**
     * Blue and magenta wool are entity anchors; purple wool is a doorway anchor,
     * with adjacent lime wool indicating the front side of that doorway.
     * Never modify a marker covered by an older room, including older-room air.
     */
    private static void generateColouredMarkers(ServerLevel level, List<Placed> layout, Random random, List<Placed> selected) {
        DoorwayData doorways = DoorwayData.get(level);
        int availableSlots = Math.max(0, Doorway.MAX_DOORWAYS - doorways.all().size());
        List<GeneratedPortal> available = new ArrayList<>();
        List<PortalPair> pairs = new ArrayList<>();
        int created = 0;

        for (Placed room : selected) {
            for (BlockPos local : room.room.serpentMarkers) {
                BlockPos pos = room.origin.offset(rotate(local, room.rotation));
                if (!ownsPosition(layout, room, pos) || !level.getBlockState(pos).is(Blocks.WOOL.blue())) continue;

                // A marker embedded in a water-filled room should not leave an air bubble.
                boolean water = false;
                for (Direction adjacent : Direction.values()) {
                    if (level.getFluidState(pos.relative(adjacent)).is(FluidTags.WATER)) {
                        water = true;
                        break;
                    }
                }
                level.setBlock(pos, (water ? Blocks.WATER : Blocks.AIR).defaultBlockState(), QUIET_STRUCTURE_FLAGS);
                var serpent = Serpents.TYPE.create(level, EntitySpawnReason.STRUCTURE);
                if (serpent != null) {
                    serpent.snapTo(pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5,
                            random.nextFloat() * 360.0F, 0.0F);
                    if (!level.addFreshEntity(serpent)) {
                        Shamaschizm.LOGGER.warn("Could not spawn a sea serpent at {}", pos);
                    }
                }
            }

            for (BlockPos local : room.room.illusionistMarkers) {
                BlockPos pos = room.origin.offset(rotate(local, room.rotation));
                if (!ownsPosition(layout, room, pos) || !level.getBlockState(pos).is(Blocks.WOOL.magenta())) continue;

                level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET_STRUCTURE_FLAGS);
                var illusionist = Illusionists.TYPE.create(level, EntitySpawnReason.STRUCTURE);
                if (illusionist != null) {
                    BlockPos targetLocal = room.room.entrance != null
                            ? room.room.entrance : room.room.exits.getFirst().local;
                    BlockPos target = room.origin.offset(rotate(targetLocal, room.rotation));
                    double dx = target.getX() - pos.getX(), dz = target.getZ() - pos.getZ();
                    float yaw = dx == 0 && dz == 0
                            ? room.rotation.rotate(room.room.entranceFace).toYRot()
                            : (float) Math.toDegrees(Math.atan2(-dx, dz));
                    illusionist.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0F);
                    illusionist.setYHeadRot(yaw);
                    illusionist.setYBodyRot(yaw);
                    if (!level.addFreshEntity(illusionist)) {
                        Shamaschizm.LOGGER.warn("Could not spawn an illusionist at {}", pos);
                    }
                }
            }

            // Record portal anchors before linking; room rotation also rotates
            // the lime-facing direction.
            for (PortalMarker marker : room.room.portals) {
                BlockPos pos = room.origin.offset(rotate(marker.local, room.rotation));
                BlockPos lime = room.origin.offset(rotate(marker.lime, room.rotation));
                if (!ownsPosition(layout, room, pos)
                        || !level.getBlockState(pos).is(Blocks.WOOL.purple())) continue;
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET_STRUCTURE_FLAGS);
                if (!ownsPosition(layout, room, lime)
                        || !level.getBlockState(lime).is(Blocks.WOOL.lime())) {
                    Shamaschizm.LOGGER.warn("Local doorway at {} lost its lime facing marker to an older room", pos);
                    continue;
                }
                if (created >= availableSlots) {
                    Shamaschizm.LOGGER.warn("Local doorway limit reached; skipped marker at {}", pos);
                    continue;
                }
                if (!level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
                    Shamaschizm.LOGGER.warn("Local doorway at {} needs a clear two-block-high opening", pos);
                    continue;
                }

                String name = "dng_" + Long.toUnsignedString(pos.asLong(), 36);
                if (doorways.get(name) != null) {
                    Shamaschizm.LOGGER.warn("Local doorway name {} already exists; not overwriting it", name);
                    continue;
                }
                Direction worldFace = room.rotation.rotate(marker.towardLime);
                Doorway doorway = new Doorway(name, Vec3.atBottomCenterOf(pos),
                        Doorway.Facing.valueOf(worldFace.name()), 1.0, 2.0, "", false);
                doorways.put(doorway);
                available.add(new GeneratedPortal(room, doorway));
                created++;
            }
            // Lime is a construction marker, not a permanent part of the portal.
            for (BlockPos local : room.room.limeMarkers) {
                BlockPos pos = room.origin.offset(rotate(local, room.rotation));
                if (ownsPosition(layout, room, pos) && level.getBlockState(pos).is(Blocks.WOOL.lime())) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET_STRUCTURE_FLAGS);
                }
            }

        }

        // Give rooms containing a single portal first choice of the closest
        // other available portal, even if that portal belongs to a multi-portal room.
        // Otherwise a lone portal could remain disabled merely because the other
        // room's endpoints were paired locally first.
        List<GeneratedPortal> singletons = available.stream()
                .filter(portal -> available.stream().filter(other -> other.room == portal.room).count() == 1)
                .toList();
        for (GeneratedPortal first : singletons) {
            if (!available.contains(first)) continue;
            GeneratedPortal nearest = null;
            double distance = Double.POSITIVE_INFINITY;
            for (GeneratedPortal candidate : available) {
                if (candidate.room == first.room) continue;
                double d = first.doorway.origin().distanceToSqr(candidate.doorway.origin());
                if (d >= 4.0 && d < distance) {
                    distance = d;
                    nearest = candidate;
                }
            }
            if (nearest != null) {
                available.remove(first);
                available.remove(nearest);
                pairs.add(new PortalPair(first.doorway, nearest.doorway));
            }
        }

        // Random reciprocal pairs within each room, using only free endpoints.
        for (Placed room : layout) {
            List<GeneratedPortal> local = new ArrayList<>();
            for (GeneratedPortal portal : available) if (portal.room == room) local.add(portal);
            Collections.shuffle(local, random);
            while (!local.isEmpty()) {
                GeneratedPortal first = local.removeLast();
                List<GeneratedPortal> possible = local.stream()
                        .filter(other -> first.doorway.origin().distanceToSqr(other.doorway.origin()) >= 4.0)
                        .toList();
                if (possible.isEmpty()) continue;
                GeneratedPortal second = possible.get(random.nextInt(possible.size()));
                local.remove(second);
                available.remove(first);
                available.remove(second);
                pairs.add(new PortalPair(first.doorway, second.doorway));
            }
        }

        // Finally connect unmatched endpoints to the nearest unmatched portal
        // in another room. Reciprocal links cannot consume an endpoint twice.
        while (!available.isEmpty()) {
            GeneratedPortal first = available.removeFirst();
            GeneratedPortal closest = null;
            double bestDistance = Double.POSITIVE_INFINITY;
            for (GeneratedPortal candidate : available) {
                if (candidate.room == first.room) continue;
                double distance = first.doorway.origin().distanceToSqr(candidate.doorway.origin());
                if (distance >= 4.0 && distance < bestDistance) {
                    bestDistance = distance;
                    closest = candidate;
                }
            }
            if (closest == null) {
                Shamaschizm.LOGGER.warn("Unpaired generated doorway {}: no available second endpoint",
                        first.doorway.name());
                continue;
            }
            available.remove(closest);
            pairs.add(new PortalPair(first.doorway, closest.doorway));
        }
        for (PortalPair pair : pairs) {
            doorways.link(pair.first.name(), pair.second.name());
            doorways.enable(pair.first.name(), true);
        }
        if (created > 0) {
            Shamaschizm.LOGGER.info("Created {} dungeon local doorways, {} active pairs",
                    created, pairs.size());
        }
    }

    /** The first planned room containing a position owns it, including its air. */
    private static boolean ownsPosition(List<Placed> layout, Placed room, BlockPos pos) {
        for (Placed candidate : layout) {
            if (candidate.box.isInside(pos)) return candidate == room;
        }
        return false;
    }

    private static void configureVaults(ServerLevel level, Placed room, List<Placed> layout) {
        for (BlockPos local : room.room.vaults) {
            BlockPos pos = room.origin.offset(rotate(local, room.rotation));
            if (!ownsPosition(layout, room, pos)) continue;
            var state = level.getBlockState(pos);
            if (!state.is(Blocks.VAULT)) {
                Shamaschizm.LOGGER.warn("Expected a vault from {} at {}, but found {}",
                        room.room.name, pos, state.getBlock());
                continue;
            }

            // Preserve FACING and OMINOUS, but erase saved vault progress/configuration.
            var cleanState = state.setValue(VaultBlock.STATE, VaultState.INACTIVE);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET_STRUCTURE_FLAGS);
            level.setBlock(pos, cleanState, QUIET_STRUCTURE_FLAGS);

            if (level.getBlockEntity(pos) instanceof VaultBlockEntity vault) {
                vault.setConfig(cleanState.getValue(VaultBlock.OMINOUS)
                        ? SCHIZM_OMINOUS_VAULT_CONFIG
                        : SCHIZM_VAULT_CONFIG);
                vault.setChanged();
            } else {
                Shamaschizm.LOGGER.error("Failed to create Schizm vault block entity at {}", pos);
            }
        }
    }
    private static java.util.BitSet existingElfRoute(List<Placed> layout){
        record Door(int room, BlockPos pos, Direction facing) {}
        List<Door> doors = new ArrayList<>();
        for (int i=0;i<layout.size();i++) {
            Placed room=layout.get(i);
            if(room.room.entrance!=null) doors.add(new Door(i,
                    room.origin.offset(rotate(room.room.entrance,room.rotation)),room.rotation.rotate(room.room.entranceFace)));
            List<OpenExit> exits=new ArrayList<>();addExits(room,exits);
            for(OpenExit exit:exits)doors.add(new Door(i,exit.position,exit.outward));
        }
        int[] parent=new int[layout.size()];java.util.Arrays.fill(parent,-1);
        BlockPos[] connection=new BlockPos[layout.size()];
        java.util.ArrayDeque<Integer> queue=new java.util.ArrayDeque<>();queue.add(0);parent[0]=0;
        int garden=-1;
        while(!queue.isEmpty()) {
            int current=queue.removeFirst();
            if(layout.get(current).room.name.equals("shamaschizm:garden1")){garden=current;break;}
            for(Door a:doors)if(a.room==current)for(Door b:doors)
                if(parent[b.room]<0 && a.pos.equals(b.pos) && a.facing==b.facing.getOpposite()) {
                    parent[b.room]=current;connection[b.room]=a.pos;queue.addLast(b.room);
                }
        }
        if(garden<0)return new java.util.BitSet();
        var result=new java.util.BitSet();
        for(int i=garden;;i=parent[i]){result.set(i);if(i==0)break;}
        return result;
    }
    public static DungeonBuildQueue.Work resumeBuild(ServerLevel level,String progress,String definition){
        return new PendingBuild(level,progress,definition);
    }
    private static final class PendingBuild implements DungeonBuildQueue.Work {
        final List<Placed> layout;
        final BlockPos origin;
        final java.util.BitSet done;
        final Map<BlockPos,Seal> seals=new java.util.LinkedHashMap<>();
        final String definition;
        int current=-1,slice=0;boolean routeFinalized;
        boolean deferredInitial,entryFinalized=true;
        long initialRandomState=-1;
        java.util.BitSet required;
        String cachedSeals;
        private static final class Seal {
            BlockState desired;final BlockState cover;
            Seal(BlockState desired,BlockState cover){this.desired=desired;this.cover=cover;}
        }
        PendingBuild(ServerLevel level,BlockPos origin,List<Placed> layout){
            this.origin=origin;this.layout=List.copyOf(layout);done=initialRooms(layout);
            required=(java.util.BitSet)done.clone();definition=definition();
        }
        PendingBuild(ServerLevel level,String saved,String definition){
            this.definition=definition;
            var meta=com.google.gson.JsonParser.parseString(definition).getAsJsonObject();
            origin=BlockPos.of(meta.get("origin").getAsLong());layout=new ArrayList<>();
            Map<String,StructureTemplate> templates=new HashMap<>();
            for(var entry:meta.getAsJsonObject("templates").entrySet())try{
                var bytes=java.util.Base64.getDecoder().decode(entry.getValue().getAsString());
                var nbt=net.minecraft.nbt.NbtIo.readCompressed(new java.io.ByteArrayInputStream(bytes),net.minecraft.nbt.NbtAccounter.unlimitedHeap());
                var template=new StructureTemplate();template.load(level.registryAccess().lookupOrThrow(Registries.BLOCK),nbt);templates.put(entry.getKey(),template);
            }catch(java.io.IOException ex){throw new IllegalStateException("Cannot restore planned template",ex);}
            for(var element:meta.getAsJsonArray("rooms")){
                var item=element.getAsJsonObject();String name=item.get("name").getAsString();
                var entry=new DungeonRoomConfig.Entry(name,item.get("tag").getAsString(),item.get("weight").getAsDouble());
                Room room=loadTemplate(level,entry,layout.isEmpty(),templates.get(name));
                if(item.get("cyan").getAsBoolean())room=throughCyan(room);
                layout.add(placed(room,BlockPos.of(item.get("pos").getAsLong()),Rotation.values()[item.get("rotation").getAsInt()]));
            }
            var state=com.google.gson.JsonParser.parseString(saved).getAsJsonObject();done=new java.util.BitSet();
            for(var element:state.getAsJsonArray("done"))done.set(element.getAsInt());
            current=state.get("current").getAsInt();slice=state.get("slice").getAsInt();
            deferredInitial=state.has("deferredInitial")&&state.get("deferredInitial").getAsBoolean();
            entryFinalized=!state.has("entryFinalized")||state.get("entryFinalized").getAsBoolean();
            required=initialRooms(layout);
            initialRandomState=state.has("initialRandomState")?state.get("initialRandomState").getAsLong():-1;
            // Old jobs already spawned elves and registered locks in their initial batch.
            routeFinalized=!state.has("routeFinalized")||state.get("routeFinalized").getAsBoolean();
            for(var element:state.getAsJsonArray("seals")){
                var record=element.getAsJsonArray();
                seals.put(BlockPos.of(record.get(0).getAsLong()),new Seal(
                    BlockState.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,record.get(1)).getOrThrow(),
                    BlockState.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,record.get(2)).getOrThrow()));
            }
        }
        @Override public String definition(){
            if(definition!=null)return definition;
            var meta=new com.google.gson.JsonObject();meta.addProperty("origin",origin.asLong());
            var templates=new com.google.gson.JsonObject();var rooms=new com.google.gson.JsonArray();
            for(Placed p:layout){
                if(!templates.has(p.room.name))templates.addProperty(p.room.name,TemplateSlices.snapshot(p.room.template));
                var item=new com.google.gson.JsonObject();item.addProperty("name",p.room.name);item.addProperty("tag",p.room.entry.tag());item.addProperty("weight",p.room.entry.weight());
                item.addProperty("pos",p.origin.asLong());item.addProperty("rotation",p.rotation.ordinal());
                item.addProperty("cyan",p.room.cyan!=null&&p.room.cyan.equals(p.room.entrance));rooms.add(item);
            }
            meta.add("templates",templates);meta.add("rooms",rooms);return meta.toString();
        }
        @Override public String snapshot(){
            var state=new com.google.gson.JsonObject();var ready=new com.google.gson.JsonArray();
            for(int i=done.nextSetBit(0);i>=0;i=done.nextSetBit(i+1))ready.add(i);
            state.addProperty("initialRandomState",initialRandomState);state.addProperty("deferredInitial",deferredInitial);state.addProperty("entryFinalized",entryFinalized);state.add("done",ready);state.addProperty("current",current);state.addProperty("slice",slice);state.addProperty("routeFinalized",routeFinalized);
            if(cachedSeals==null){
                var barriers=new com.google.gson.JsonArray();seals.forEach((p,s)->{
                    var a=new com.google.gson.JsonArray();a.add(p.asLong());
                    a.add(BlockState.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE,s.desired).getOrThrow());
                    a.add(BlockState.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE,s.cover).getOrThrow());barriers.add(a);
                });cachedSeals=barriers.toString();
            }
            String progress=state.toString();return progress.substring(0,progress.length()-1)+",\"seals\":"+cachedSeals+"}";
        }
        private static java.util.BitSet initialRooms(List<Placed> layout){
            int n=layout.size();int[] parent=new int[n];java.util.Arrays.fill(parent,-1);parent[0]=0;
            Map<BlockPos,List<Integer>> doors=new HashMap<>();
            for(int i=0;i<n;i++){
                var room=layout.get(i);var markers=new java.util.HashSet<>(room.room.markers);
                if(room.room.entrance!=null)markers.add(room.room.entrance);
                if(room.room.cyan!=null)markers.add(room.room.cyan);
                for(BlockPos local:markers)doors.computeIfAbsent(room.origin.offset(rotate(local,room.rotation)),p->new ArrayList<>()).add(i);
            }
            List<java.util.Set<Integer>> neighbors=new ArrayList<>();for(int i=0;i<n;i++)neighbors.add(new java.util.HashSet<>());
            for(var group:doors.values())for(int a:group)for(int b:group)if(a!=b)neighbors.get(a).add(b);
            var queue=new java.util.ArrayDeque<Integer>();queue.add(0);var order=new ArrayList<Integer>();
            while(!queue.isEmpty()){
                int a=queue.removeFirst();order.add(a);
                for(int b:neighbors.get(a).stream().sorted().toList())if(parent[b]<0){parent[b]=a;queue.add(b);}
            }
            var required=new java.util.BitSet();for(int i=0;i<Math.min(12,order.size());i++)required.set(order.get(i));
            for(int i=0;i<n;i++){
                var room=layout.get(i).room;
                if(!room.portals.isEmpty()||room.cyan!=null)required.set(i);
                // Load the immediate surroundings of portal rooms before allowing remote views.
                if(!room.portals.isEmpty())for(int neighbor:neighbors.get(i))required.set(neighbor);
            }
            for(int i=required.nextSetBit(0);i>=0;i=required.nextSetBit(i+1)){
                if(parent[i]<0){required.set(0,n);return required;}
                for(int p=i;p!=0;p=parent[p])required.set(p);
            }
            // If an unusual template topology cannot be verified, use the safe full-load fallback.
            if(order.size()!=n)required.set(0,n);
            return required;
        }
        void place(ServerLevel level,int index,BoundingBox clip){
            Placed room=layout.get(index);var settings=settings(room.rotation);
            List<BoundingBox> older=new ArrayList<>();for(int i=0;i<index;i++)older.add(layout.get(i).box);
            settings.addProcessor(new OlderRoomPriorityProcessor(older));if(clip!=null)settings.setBoundingBox(clip);
            var b=room.box;var bounds=new AABB(b.minX(),b.minY(),b.minZ(),b.maxX()+1,b.maxY()+1,b.maxZ()+1);
            var before=new java.util.HashSet<java.util.UUID>();
            for(PlantedSwordEntity sword:level.getEntitiesOfClass(PlantedSwordEntity.class,bounds))before.add(sword.getUUID());
            StructureTemplate template=clip==null?room.room.template:TemplateSlices.slice(level,room.room.template,room.rotation,room.origin,clip);
            if(template!=null&&!template.placeInWorld(level,room.origin,room.origin,settings,level.getRandom(),QUIET_STRUCTURE_FLAGS))throw new IllegalStateException("Room placement failed: "+room.room.name);
            for(PlantedSwordEntity sword:level.getEntitiesOfClass(PlantedSwordEntity.class,bounds))if(!before.contains(sword.getUUID()))sword.markGeneratedInRoom();
            // A slice can touch a sealed shared wall. Preserve its intended state and re-cover it before packets flush.
            seals.forEach((pos,seal)->{
                if(clip==null||!clip.isInside(pos))return;
                if(ownsPosition(layout,room,pos)){
                    var actual=level.getBlockState(pos);
                    if(!actual.equals(seal.desired)){seal.desired=actual;cachedSeals=null;}
                }
                if(!level.getBlockState(pos).equals(seal.cover))level.setBlock(pos,seal.cover,QUIET_STRUCTURE_FLAGS);
            });
        }
        void sealFrontiers(ServerLevel level){
            for(int i=0;i<layout.size();i++)if(done.get(i))for(int j=0;j<layout.size();j++)if(!done.get(j)){
                var a=layout.get(i).box;var b=layout.get(j).box;if(!a.intersects(b))continue;
                for(BlockPos mutable:BlockPos.betweenClosed(Math.max(a.minX(),b.minX()),Math.max(a.minY(),b.minY()),Math.max(a.minZ(),b.minZ()),Math.min(a.maxX(),b.maxX()),Math.min(a.maxY(),b.maxY()),Math.min(a.maxZ(),b.maxZ()))){
                    BlockPos p=mutable.immutable();if(seals.containsKey(p))continue;
                    BlockState desired=level.getBlockState(p),cover=desired;
                    if(level.getBlockEntity(p)==null&&(desired.getCollisionShape(level,p).isEmpty()||!desired.getFluidState().isEmpty()))cover=Blocks.STONE.defaultBlockState();
                    seals.put(p,new Seal(desired,cover));cachedSeals=null;level.setBlock(p,cover,QUIET_STRUCTURE_FLAGS);
                }
            }
        }
        private double distanceSquared(ServerLevel level,BoundingBox b){
            double closest=Double.POSITIVE_INFINITY;
            for(var p:level.players()){
                double dx=Math.max(0,Math.max(b.minX()-p.getX(),p.getX()-b.maxX()));
                double dy=Math.max(0,Math.max(b.minY()-p.getY(),p.getY()-b.maxY()));
                double dz=Math.max(0,Math.max(b.minZ()-p.getZ(),p.getZ()-b.maxZ()));
                closest=Math.min(closest,dx*dx+dy*dy+dz*dz);
            }return closest;
        }
        @Override public boolean entryReady(){return entryFinalized;}
        @Override public int step(ServerLevel level){
            if(deferredInitial&&!entryFinalized){
                var pending=(java.util.BitSet)required.clone();pending.andNot(done);
                if(pending.isEmpty()){
                    List<Placed> initial=new ArrayList<>();for(int i=required.nextSetBit(0);i>=0;i=required.nextSetBit(i+1))initial.add(layout.get(i));
                    finishRooms(level,initial,layout,initialRandomState<0?new Random(level.getSeed()^origin.asLong()):DungeonRandom.restore(initialRandomState),true);
                    registerRouteLocks(level,layout);entryFinalized=true;sealFrontiers(level);return 1;
                }
            }
            boolean released=level.getGameTime()%20==0&&releaseSeals(level);
            if(done.cardinality()==layout.size()){
                if(!routeFinalized){finishRoute(level,layout);routeFinalized=true;return 1;}
                return seals.isEmpty()?2:released?1:0;
            }
            if(current<0){
                double nearest=Double.POSITIVE_INFINITY;
                for(int i=0;i<layout.size();i++)if(!done.get(i)){
                    if(!entryFinalized&&!required.get(i))continue;
                    double distance=distanceSquared(level,layout.get(i).box);
                    if(distance<16*16)continue;
                    if(current<0||distance<nearest){current=i;nearest=distance;}
                }
                if(current<0)return released?1:0;slice=0;
            }
            var room=layout.get(current);var b=room.box;
            if(distanceSquared(level,b)<16*16)return released?1:0;
            int nx=(b.getXSpan()+15)/16,ny=(b.getYSpan()+15)/16,nz=(b.getZSpan()+15)/16;
            int x=slice%nx,y=(slice/nx)%ny,z=slice/(nx*ny);
            var clip=new BoundingBox(b.minX()+x*16,b.minY()+y*16,b.minZ()+z*16,Math.min(b.maxX(),b.minX()+x*16+15),Math.min(b.maxY(),b.minY()+y*16+15),Math.min(b.maxZ(),b.minZ()+z*16+15));
            place(level,current,clip);slice++;
            if(slice>=nx*ny*nz){
                // Finalizers must see the real markers/vault states, not temporary covers.
                seals.forEach((pos,seal)->{if(ownsPosition(layout,room,pos))level.setBlock(pos,seal.desired,QUIET_STRUCTURE_FLAGS);});
                if(entryFinalized)finishRooms(level,List.of(room),layout,new Random(level.getSeed()^room.origin.asLong()),false);
                seals.forEach((pos,seal)->{if(ownsPosition(layout,room,pos)){seal.desired=level.getBlockState(pos);cachedSeals=null;level.setBlock(pos,seal.cover,QUIET_STRUCTURE_FLAGS);}});
                done.set(current);current=-1;slice=0;
                if(entryFinalized)sealFrontiers(level);
            }
            return 1;
        }
        private boolean releaseSeals(ServerLevel level){
            boolean changed=false;
            var iterator=seals.entrySet().iterator();
            while(iterator.hasNext()){
                var entry=iterator.next();BlockPos pos=entry.getKey();boolean needed=false;
                for(int i=0;i<layout.size();i++)if(!done.get(i)&&layout.get(i).box.isInside(pos)){needed=true;break;}
                if(needed)continue;
                for(var player:level.players())if(player.distanceToSqr(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)<48*48){needed=true;break;}
                if(!needed){
                    if(level.getBlockState(pos).equals(entry.getValue().cover))level.setBlock(pos,entry.getValue().desired,QUIET_STRUCTURE_FLAGS);
                    iterator.remove();cachedSeals=null;changed=true;
                }
            }
            return changed;
        }
        @Override public boolean protects(BlockPos p){
            if(seals.containsKey(p))return true;
            for(int i=0;i<layout.size();i++)if(!done.get(i)&&layout.get(i).box.isInside(p))return true;
            return false;
        }
    }
}

