package script.library;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import script.dictionary;
import script.obj_id;
import script.library.outpost_release.Entry;

/** Signed cell graphs. Engine-facing code supplies observations while holding
 * its normal room admission barrier. These scripts never create portal objects. */
public final class outpost_geography_rooms extends outpost_geography_data
{
    private outpost_geography_rooms() {}

    private static final class Components
    {
        final int[] parent;
        Components(int count)
        {
            parent=new int[count];
            for (int i=0;i<count;i++) parent[i]=i;
        }
        int root(int i)
        {
            while (i != parent[i]) i=parent[i];
            return i;
        }
        boolean join(int a, int b)
        {
            a=root(a); b=root(b);
            if (a==b) return false;
            parent[b]=a;
            return true;
        }
    }

    /** A policy proposal, in cell and doorway order. This alone cannot
     * attest to an installed or staged product. All distances are local cm. */
    public static final class VaultLayer
    {
        private final int level;
        private final int[] floor, depth;
        private final boolean[] access, doors;
        private VaultLayer(int waterline, int[] floors, int[] depths, boolean[] passable, boolean[] openDoors)
        {
            checkGeo(floors != null && floors.length > 0 && floors.length <= 128 &&
                depths != null && depths.length == floors.length && passable != null &&
                passable.length == floors.length && openDoors != null && openDoors.length <= 256,
                "Incomplete vault layer");
            level=waterline; floor=floors.clone(); depth=depths.clone();
            access=passable.clone(); doors=openDoors.clone();
        }
        private boolean matches(VaultLayer observation)
        {
            return observation != null && level==observation.level && Arrays.equals(floor,observation.floor)
                && Arrays.equals(depth,observation.depth) && Arrays.equals(access,observation.access)
                && Arrays.equals(doors,observation.doors);
        }
        public int waterlineCm() { return level; }
        public int[] floorsCm() { return floor.clone(); }
        public int[] depthCm() { return depth.clone(); }
        public boolean[] walkable() { return access.clone(); }
        public boolean[] openDoors() { return doors.clone(); }
    }

    public enum VaultSource { INSTALLED, STAGED }

    /** Keep the building closed and hold its publication barrier while reading.
     * Each call reads a fresh product, including during recovery after a switch. */
    public interface VaultReader
    {
        VaultReading read(obj_id building, VaultSource source) throws InterruptedException;
    }

    /** Actual native data, in policy order. Preserve the observed building,
     * room IDs and both native door endpoints alongside the readback. */
    public static final class VaultReading
    {
        private final VaultSource source;
        private final obj_id building;
        private final obj_id[] cells,from,to;
        private final VaultLayer layer;

        public VaultReading(VaultSource source, obj_id building, obj_id[] cells, obj_id[] from, obj_id[] to,
            int waterline, int[] floors, int[] depths, boolean[] passable, boolean[] openDoors)
        {
            layer=new VaultLayer(waterline,floors,depths,passable,openDoors);
            checkGeo(source!=null && isIdValid(building) && cells!=null && cells.length==layer.floor.length
                && from!=null && to!=null && from.length==layer.doors.length && to.length==from.length,
                "Include every surveyed room and both endpoints of each doorway");
            this.source=source; this.building=building;
            this.cells=cells.clone(); this.from=from.clone(); this.to=to.clone();
        }
    }

    private static final class Vault
    {
        final String initial;
        final obj_id host;
        final obj_id[] cells;
        final int[] from, to;
        final Map<String,Integer> rooms = new LinkedHashMap<>();
        final Map<String,VaultLayer> levels = new LinkedHashMap<>();
        Vault(Policy p, obj_id building)
        {
            p.local();
            String[] target=p.read("vault",2);
            checkGeo(geoHost(building) && building.getValue()==whole(target[0],1,Long.MAX_VALUE),
                "Survey the approved building");
            host=building;
            initial=label(target[1]);
            int n=p.count("rooms",2,128), exits=0;
            cells=new obj_id[n];
            Set<obj_id> identities=new HashSet<>();
            int[] floor=new int[n];
            boolean[] exit=new boolean[n];
            for (int i=0;i<n;i++)
            {
                String[] row=p.read("floor",3);
                String name=label(row[0]);
                cells[i]=getCellId(building,name);
                checkGeo(rooms.put(name,i)==null && geoHost(cells[i]) && identities.add(cells[i])
                    && name.equals(getCellName(cells[i])) && host.equals(getTopMostContainer(cells[i])),
                    "Unknown or repeated vault cell");
                floor[i]=cm(row[1]);
                exit[i]="exit".equals(row[2]);
                if (exit[i]) exits++;
                else checkGeo("room".equals(row[2]), "Expected a room or exit");
            }
            String[] actual=getCellNames(building);
            checkGeo(actual!=null && actual.length==n && rooms.keySet().equals(new HashSet<>(Arrays.asList(actual))),
                "Survey every native cell before changing gallery access");
            checkGeo(exits>0 && exits<n, "Keep an independent dry extraction cell");
            int m=p.count("doors",n-1,256);
            from=new int[m]; to=new int[m];
            Set<String> pairs=new HashSet<>();
            for (int j=0;j<m;j++)
            {
                String[] door=p.read("door",2);
                checkGeo(rooms.containsKey(door[0]) && rooms.containsKey(door[1]) &&
                    door[0].compareTo(door[1])<0 && pairs.add(door[0]+"/"+door[1]), "Invalid or repeated doorway");
                from[j]=rooms.get(door[0]); to[j]=rooms.get(door[1]);
            }
            int steps=p.count("levels",2,32);
            int last=Integer.MIN_VALUE;
            for (int s=0;s<steps;s++)
            {
                String[] row=p.read("level",3);
                int level=cm(row[1]), wade=(int)whole(row[2],0,LIMIT);
                checkGeo(level>last, "Water levels must increase");
                last=level;
                int[] depth=new int[n];
                boolean[] access=new boolean[n], open=new boolean[m];
                Components graph=new Components(n+1);
                for (int i=0;i<n;i++)
                {
                    depth[i]=Math.max(0,level-floor[i]);
                    access[i]=depth[i]<=wade;
                    if (exit[i])
                    {
                        checkGeo(depth[i]==0, "Refill would cover a required exit");
                        graph.join(i,n);
                    }
                }
                for (int j=0;j<m;j++)
                    if ((open[j]=access[from[j]] && access[to[j]])) graph.join(from[j],to[j]);
                for (int i=0;i<n;i++)
                    checkGeo((s!=0 || access[i]) && (!access[i] || graph.root(i)==graph.root(n)),
                        "An open room has no route to a dry exit");
                checkGeo(levels.put(label(row[0]),new VaultLayer(level,floor,depth,access,open))==null,
                    "Repeated water level");
            }
            checkGeo(levels.containsKey(initial), "Unknown initial water level");
            p.end();
        }

        VaultLayer level(String name)
        {
            VaultLayer layer=levels.get(name);
            checkGeo(layer!=null, "Unknown water level");
            return layer;
        }

        VaultLayer observed(VaultReader reader, VaultSource source) throws InterruptedException
        {
            checkGeo(reader!=null,"The native building reader is unavailable");
            VaultReading reading=reader.read(host,source);
            checkGeo(reading!=null && reading.source==source && host.equals(reading.building)
                && Arrays.equals(cells,reading.cells) && from.length==reading.from.length,
                "Read the correct product on the original building in room order");
            for (int i=0; i<from.length; i++)
                checkGeo(cells[from[i]].equals(reading.from[i]) && cells[to[i]].equals(reading.to[i]),
                    "Observed doorway endpoints differ from the approved layout");
            return reading.layer;
        }

        void clear(obj_id building, VaultLayer next)
        {
            ArrayDeque<obj_id> containers=new ArrayDeque<>();
            Set<obj_id> seen=new HashSet<>();
            for (Map.Entry<String,Integer> cell : rooms.entrySet())
            {
                obj_id room=getCellId(building,cell.getKey());
                checkGeo(geoHost(room) && cells[cell.getValue()].equals(room),"Vault room changed during survey");
                if (next.access[cell.getValue()]) continue;
                checkGeo(seen.add(room),"Repeated native cell");
                containers.add(room);
            }
            while (!containers.isEmpty())
            {
                obj_id[] occupants=getContents(containers.remove());
                checkGeo(occupants!=null && occupants.length<=8192-seen.size(), "Incomplete gallery occupancy survey");
                for (obj_id actor : occupants)
                {
                    checkGeo(geoHost(actor) && seen.add(actor) && !isMob(actor) && !isPlayer(actor),
                        "Evacuate every creature from the lower gallery before closing it");
                    containers.add(actor);
                }
            }
        }
    }

    /** Prepare native products without changing any saved state. */
    public static VaultLayer vaultLayer(String id, obj_id building, String level) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M463");
        outpost_extension.authorize(rule,building);
        return new Vault(new Policy(rule),building).level(level);
    }

    public enum VaultRisk { SILENT, CHANGING, CLOSED }

    /** Re-read on the owning building after a native cell arrival. This
     * warning never grants access or infers a water level from an actor. */
    public static VaultRisk vaultArrival(String id, obj_id building, obj_id cell, obj_id player)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M463");
        Policy p=new Policy(rule);
        String[] state=p.state(building);
        if (state==null) return VaultRisk.SILENT;
        String pin="outpost.extensions."+rule.value("scope");
        checkGeo(geoHost(cell) && hasScript(building,"outpost.world.geography_vault")
            && hasScript(cell,"outpost.world.geography_vault")
            && id.equals(getStringObjVar(building,"outpost.geography.vault"))
            && id.equals(getStringObjVar(cell,"outpost.geography.vault"))
            && id.equals(getStringObjVar(cell,pin+".entry"))
            && rule.fingerprint.equals(getStringObjVar(cell,pin+".pin"))
            && building.equals(getTopMostContainer(cell)), "Enroll the receiving cell and its original vault");
        if (!cell.equals(actorHere(player).cell)) return VaultRisk.SILENT;
        Vault vault=new Vault(p,building);
        Integer index=vault.rooms.get(getCellName(cell));
        checkGeo(index!=null && (state.length==1 || state.length==2), "Reconcile the vault and its occupied cells");
        boolean current=vault.level(state[0]).access[index];
        if (state.length==2)
        {
            boolean proposed=vault.level(state[1]).access[index];
            return current && proposed ? VaultRisk.SILENT : VaultRisk.CHANGING;
        }
        return current ? VaultRisk.SILENT : VaultRisk.CLOSED;
    }

    /** Save an intent before the host changes water, collision and door state together. */
    public static void stageFlood(String id, obj_id building, String next, VaultReader reader)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M463");
        Policy p=new Policy(rule);
        String[] state=p.state(building);
        Vault vault=new Vault(p,building);
        checkGeo(state==null || state.length==1, "Observe the pending water level before retrying");
        String prior=state==null ? vault.initial : state[0];
        VaultLayer pending=vault.level(next);
        checkGeo(!prior.equals(next) && vault.level(prior).matches(vault.observed(reader,VaultSource.INSTALLED))
            && pending.matches(vault.observed(reader,VaultSource.STAGED)),
            "Floor, water and traversal must match the old and proposed levels");
        vault.clear(building,pending);
        p.save(building,state,prior,next);
    }

    /** Recovery can settle only on an observed complete old or complete new layer. */
    public static String settleFlood(String id, obj_id building, VaultReader reader) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M463");
        Policy p=new Policy(rule);
        String[] state=p.state(building);
        Vault vault=new Vault(p,building);
        checkGeo(state!=null && (state.length==1 || state.length==2), "Missing water transition record");
        VaultLayer installed=vault.observed(reader,VaultSource.INSTALLED);
        String active=state.length==2 && vault.level(state[1]).matches(installed) ? state[1] : state[0];
        checkGeo(vault.level(active).matches(installed), "Keep access closed until the layers agree");
        vault.clear(building,installed);
        if (state.length==2) p.save(building,state,active);
        else checkGeo(Arrays.equals(state,p.state(building)), "Water level changed during observation");
        return active;
    }

    public static final class Expedition
    {
        public final String from, extraction, receipt;
        private final Map<String,String> rooms;
        private final String[] connections;
        Expedition(String from, String extraction, Map<String,String> rooms, String[] connections, String receipt)
        {
            this.from=from; this.extraction=extraction; this.rooms=Collections.unmodifiableMap(rooms);
            this.connections=connections.clone();
            this.receipt=receipt;
        }
        public Map<String,String> roomDigests() { return rooms; }
        public String[] connections() { return connections.clone(); }
    }

    private static final class Door
    {
        final int a,b;
        final String pair, priority;
        Door(String[] r, Map<String,Integer> rooms, Set<String> sockets, String run)
        {
            checkGeo(rooms.containsKey(r[0]) && rooms.containsKey(r[6]) && !r[0].equals(r[6]),
                "A portal joins two distinct approved rooms");
            a=rooms.get(r[0]); b=rooms.get(r[6]);
            String left=r[0]+"."+label(r[1]), right=r[6]+"."+label(r[7]);
            checkGeo(sockets.add(left) && sockets.add(right) && label(r[2]).equals(r[8]) &&
                size(r[4])==size(r[10]) && size(r[5])==size(r[11]) &&
                among(new String[]{"ns","sn","ew","we","ud","du"},r[3]+r[9]),
                "Portal sockets must be unique, opposite and dimensionally compatible");
            pair=left+"="+right;
            priority=hashText(run+"/"+pair);
        }
    }

    /** A deterministic spanning tree of compatible sockets, pinned to the
     * actual native run identity. A later attempt reloads the identical tree. */
    public static Expedition expedition(String id, obj_id controller) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M465");
        return selectExpedition(rule,controller,true);
    }

    /** Recovery may reopen a previously selected layout only. Attaching a
     * watcher in the middle of an older run cannot allocate a different one. */
    public static Expedition resumeExpedition(String id, obj_id controller) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M465");
        return selectExpedition(rule,controller,false);
    }

    private static String layoutReceipt(Policy p, String[] recorded)
    {
        return hashText(p.seal+"/"+String.join("\n",recorded));
    }

    private static void requireSameInstance(Policy p, obj_id controller) throws InterruptedException
    {
        if (hasScript(controller,"outpost.systems.return_watch"))
            checkGeo(p.base.id.equals(getStringObjVar(controller,"outpost.systems.returnId")) &&
                p.base.fingerprint.equals(getStringObjVar(controller,"outpost.systems.returnPin")),
                "The hive and native return watcher must use the same reviewed instance");
    }

    private static Expedition selectExpedition(Entry rule, obj_id controller, boolean allowNew)
        throws InterruptedException
    {
        Policy p=new Policy(rule);
        p.local();
        String[] state=p.state(controller);
        checkGeo(allowNew || state!=null,"No earlier layout is available for this native session");
        // The stock instance.isInstanceActive stub always returns false. Read
        // the authoritative state populated by startNewInstance instead.
        checkGeo(hasScript(controller,"systems.instance.instance_manager") &&
            p.base.value("zone").equals(instance.getInstanceName(controller)),
            "An active native instance manager is required");
        dictionary bounds=buildout(controller);
        requireSameInstance(p,controller);
        obj_id owner=instance.getInstanceOwner(controller);
        int start=instance.getInstanceStartTime(controller);
        int now=getGameTime();
        dictionary settings=dataTableGetRow(instance.INSTANCE_DATATABLE,p.base.value("zone"));
        checkGeo(settings!=null && !settings.isEmpty() && settings.getInt("lockoutTimer")==instance.RESET_DAILY
            && p.base.integer("capacity")==settings.getInt("max_players") && isIdValid(owner)
            && !controller.equals(owner) && start>=0 && now>=start && (long)now<(long)start+settings.getInt("time_limit")
            && instance.getInstanceTeam(controller)==1 && "none".equals(instance.getPlayerList(controller,2)),
            "The original native team or instance time window is unavailable");
        obj_id[] party=instance.getPlayersInPlayerList(instance.getPlayerList(controller,1));
        checkGeo(party!=null && party.length>0 && party.length<=p.base.integer("capacity"),
            "Read the current native instance party");
        Set<obj_id> members=new HashSet<>();
        for (obj_id member : party)
            checkGeo(isIdValid(member) && members.add(member), "Invalid or duplicate party member");
        checkGeo(members.contains(owner), "The native instance owner must be in the party");
        String run=controller.getValue()+"/"+owner.getValue()+"/"+start;
        String[] terminals=p.read("hive",2);
        Map<String,Integer> cells=new LinkedHashMap<>();
        Map<String,String> templates=new LinkedHashMap<>();
        int n=p.count("rooms",2,64);
        for (int i=0;i<n;i++)
        {
            String[] row=p.read("room",2);
            checkGeo(cells.put(label(row[0]),i)==null && row[1].matches("[0-9a-f]{64}"), "Invalid room or template digest");
            templates.put(row[0],row[1]);
        }
        checkGeo(cells.containsKey(terminals[0]) && cells.containsKey(terminals[1]) && !terminals[0].equals(terminals[1]),
            "Select a distinct entry and extraction");
        int links=p.count("links",n-1,256);
        Set<String> sockets=new HashSet<>();
        List<Door> candidates=new ArrayList<>();
        for (int i=0;i<links;i++) candidates.add(new Door(p.read("link",12),cells,sockets,run));
        p.end();
        Collections.sort(candidates,Comparator.comparing((Door d)->d.priority));
        Components graph=new Components(n);
        List<String> chosen=new ArrayList<>();
        for (Door link : candidates)
            if (graph.join(link.a,link.b)) chosen.add(link.pair);
        checkGeo(chosen.size()==n-1, "Hive has no complete route to extraction");
        String[] record=new String[n];
        record[0]=run+"/"+areaIdentity(controller,bounds);
        for (int i=1;i<n;++i) record[i]=chosen.get(i-1);
        if (state==null) p.save(controller,null,record);
        else checkGeo(Arrays.equals(state,record), "Restore the original hive or use its safe exit");
        return new Expedition(terminals[0],terminals[1],templates,chosen.toArray(new String[0]),layoutReceipt(p,record));
    }

    /** Check real installed descriptors, not expected hashes supplied by the player. */
    public static void verifyExpedition(String id, obj_id controller, Map<String,byte[]> installed, String[] links)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M465");
        outpost_extension.authorize(rule,controller);
        Expedition layout=selectExpedition(rule,controller,!hasScript(controller,"outpost.world.geography_hive"));
        checkGeo(installed!=null && installed.size()==layout.rooms.size() && links!=null &&
            links.length==layout.connections.length && new HashSet<>(Arrays.asList(links)).equals(new HashSet<>(Arrays.asList(layout.connections))),
            "Incomplete or different room layout");
        long total=0;
        for (Map.Entry<String,String> room : layout.rooms.entrySet())
        {
            byte[] bytes=installed.get(room.getKey());
            checkGeo(bytes!=null && bytes.length>0 && (total+=bytes.length)<=16777216 &&
                sha(bytes).equals(room.getValue()), "Restore the approved room before admitting players");
        }
    }

    /** Only the owner of the native close callback may retire the active layout. */
    public static void endExpedition(String id, obj_id controller) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M465");
        checkGeo(closeExpedition(rule,controller,null),"The original hive still has visitors");
    }

    /** A delayed callback must refer to exactly the same recorded run and
     * selected links. A later native session cannot inherit its cleanup.
     * False means the area still has players. Other failures raise a hold. */
    public static boolean retireExpedition(String id, obj_id controller, String receipt) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M465");
        checkGeo(receipt!=null && receipt.matches("[0-9a-f]{64}"),"Missing or invalid hive closure receipt");
        return closeExpedition(rule,controller,receipt);
    }

    // Native population treats a null scan as empty. Confirm the manager
    // actually has a defined buildout before using that convention.
    private static dictionary buildout(obj_id controller) throws InterruptedException
    {
        script.location here=getLocation(trial.getTop(controller));
        script.location actual=getLocation(controller);
        checkGeo(here!=null && here.area!=null && actual!=null && here.area.equals(actual.area),
            "The original instance scene is unavailable");
        int row=locations.getBuildoutAreaRow(here);
        checkGeo(row>=0,"No native buildout covers this instance manager");
        dictionary bounds=utils.getCoordinatesInBuildoutRow(here.area,row);
        checkGeo(bounds!=null && bounds.containsKey("x1") && bounds.containsKey("x2")
            && bounds.containsKey("z1") && bounds.containsKey("z2"),"Missing instance bounds");
        float x1=bounds.getFloat("x1"), x2=bounds.getFloat("x2");
        float z1=bounds.getFloat("z1"), z2=bounds.getFloat("z2");
        checkGeo(Float.isFinite(x2-x1) && Float.isFinite(z2-z1) && x1<x2 && z1<z2
            && here.x>=x1 && here.x<=x2 && here.z>=z1 && here.z<=z2,
            "The manager must be inside its original buildout");
        return bounds;
    }

    private static String areaIdentity(obj_id controller, dictionary bounds) throws InterruptedException
    {
        return hashText(getLocation(controller).area+"/"+bounds.getFloat("x1")+"/"+bounds.getFloat("x2")
            +"/"+bounds.getFloat("z1")+"/"+bounds.getFloat("z2"));
    }

    private static boolean closeExpedition(Entry rule, obj_id controller, String receipt) throws InterruptedException
    {
        Policy p=new Policy(rule);
        p.local();
        String[] prior=p.state(controller);
        requireSameInstance(p,controller);
        if (receipt!=null)
            checkGeo(prior!=null && receipt.equals(layoutReceipt(p,prior)), "A different expedition owns this record");
        checkGeo(hasScript(controller,"systems.instance.instance_manager") &&
            p.base.value("zone").equals(instance.getInstanceName(controller)) &&
            utils.hasScriptVar(controller,instance.INSTANCE_OWNER) && controller.equals(instance.getInstanceOwner(controller)) &&
            utils.hasScriptVar(controller,instance.INSTANCE_START_TIME) && instance.getInstanceStartTime(controller)==-1 &&
            utils.hasScriptVar(controller,instance.INSTANCE_TEAM) && instance.getInstanceTeam(controller)==-1 &&
            "none".equals(instance.getPlayerList(controller,1)) && "none".equals(instance.getPlayerList(controller,2)),
            "Preserve the layout until the original instance closes");
        dictionary bounds=buildout(controller);
        checkGeo(prior==null || prior[0].endsWith("/"+areaIdentity(controller,bounds)),
            "Recover the original instance area before closing the run");
        obj_id[] players=utils.getPlayersInBuildoutDimensions(getLocation(controller).area,
            bounds.getFloat("x1"),bounds.getFloat("x2"),bounds.getFloat("z1"),bounds.getFloat("z2"));
        if (players!=null && players.length>0) return false;
        if (prior!=null)
        {
            checkGeo(prior.length>=2 && prior[0].startsWith(controller.getValue()+"/")
                && Arrays.equals(prior,p.state(controller)),"Reconcile the original layout before retirement");
            removeObjVar(controller,p.key);
            checkGeo(p.state(controller)==null, "The prior layout still needs reconciliation");
        }
        return true;
    }
}
