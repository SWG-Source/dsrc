package script.library;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import script.location;
import script.obj_id;
import script.library.outpost_release.Entry;
import script.library.outpost_geography_travel.Address;

/** Admission and cutover guards. No method issues a deed or moves an object. */
public final class outpost_geography_release extends outpost_geography_grid
{
    private outpost_geography_release() {}

    private static String digest(byte[] source)
    {
        checkGeo(source != null && source.length > 0 && source.length <= 16 * 1024 * 1024,
            "Read a complete, bounded native inventory");
        return sha(source);
    }

    /** From an authoritative land and house inventory under a transfer freeze.
     * Both saved arrival and doorway must refer to the same exterior cell. */
    public static final class Occupancy
    {
        public final String revision, parcel, inventory;
        public final long house, owner;
        public final int column, row, width, height, doorColumn, doorRow, returnColumn, returnRow;

        public Occupancy(String revision, String parcel, long house, long owner,
            int column, int row, int width, int height, int doorColumn, int doorRow,
            int returnColumn, int returnRow, byte[] furnishings)
        {
            this.revision=revision; this.parcel=label(parcel); this.house=house; this.owner=owner;
            this.column=column; this.row=row; this.width=width; this.height=height;
            this.doorColumn=doorColumn; this.doorRow=doorRow;
            this.returnColumn=returnColumn; this.returnRow=returnRow;
            inventory=digest(furnishings);
        }
    }

    public static final class Parcel
    {
        public final String name;
        public final long house, owner;
        public final int width, height, oldColumn, oldRow, newColumn, newRow, oldDoorX, oldDoorZ, newDoorX, newDoorZ;
        private final int slot;

        private Parcel(Grid g, String[] row, int slot, boolean[] before, boolean[] after)
        {
            this.slot=slot;
            name=label(row[0]); house=whole(row[1],1,Long.MAX_VALUE); owner=whole(row[2],1,Long.MAX_VALUE);
            width=(int)whole(row[3],1,g.width); height=(int)whole(row[4],1,g.height);
            oldColumn=(int)whole(row[5],0,g.width-width); oldRow=(int)whole(row[6],0,g.height-height);
            newColumn=(int)whole(row[7],0,g.width-width); newRow=(int)whole(row[8],0,g.height-height);
            oldDoorX=(int)whole(row[9],0,g.width-1); oldDoorZ=(int)whole(row[10],0,g.height-1);
            newDoorX=(int)whole(row[11],0,g.width-1); newDoorZ=(int)whole(row[12],0,g.height-1);
            mark(g,before,oldColumn,oldRow,oldDoorX,oldDoorZ);
            mark(g,after,newColumn,newRow,newDoorX,newDoorZ);
        }

        private void mark(Grid g, boolean[] mask, int x, int z, int dx, int dz)
        {
            int gap=Math.max(0,Math.max(x-dx,dx-x-width+1))+Math.max(0,Math.max(z-dz,dz-z-height+1));
            checkGeo(gap==1,"House return must open immediately outside a footprint edge");
            for (int j=z; j<z+height; ++j)
                for (int i=x; i<x+width; ++i)
                {
                    int cell=g.index(i,j);
                    checkGeo(!mask[cell],"Two occupied parcels intersect");
                    mask[cell]=true;
                }
        }

        private void match(Policy p, Occupancy observed, boolean placed)
        {
            checkGeo(observed!=null && p.base.value(placed?"deployment":"base").equals(observed.revision)
                && name.equals(observed.parcel) && house==observed.house && owner==observed.owner
                && width==observed.width && height==observed.height
                && observed.column==(placed?newColumn:oldColumn) && observed.row==(placed?newRow:oldRow)
                && observed.doorColumn==(placed?newDoorX:oldDoorX) && observed.doorRow==(placed?newDoorZ:oldDoorZ)
                && observed.returnColumn==observed.doorColumn && observed.returnRow==observed.doorRow,
                "Owner, footprint, doorway or saved arrival changed. Hold this planet revision.");
        }
    }

    /** The approved geometry alone carries no authority to reserve a lot.
     * The live inventory and installed terrain are checked by Reconstruction. */
    private static final class Layout
    {
        final Map<String,Parcel> parcels=new LinkedHashMap<>();
        final Grid grid;
        final ArrayList<int[]> protectedRoutes=new ArrayList<>();
        final byte[] nav;
        final boolean[] oldMask,newMask;
        final int access;

        Layout(Policy p)
        {
            grid=new Grid(p);
            nav=passageChecks(p,grid,protectedRoutes);
            String[] road=p.read("road",1);
            int selected=-1;
            for (String entry : p.base.list("access"))
            {
                String[] point=entry.split(":");
                if (!point[0].equals(road[0])) continue;
                int x=cm(point[1]), z=cm(point[2]);
                checkGeo(selected<0 && grid.inside(x,z,0), "Select exactly one approved road within the rebuilt patch");
                selected=grid.index((x-grid.west)/grid.pitch,(z-grid.south)/grid.pitch);
            }
            access=selected;
            checkGeo(access>=0,"Select a known road access point");
            int count=p.count("parcels",1,256);
            oldMask=new boolean[grid.cells];
            newMask=new boolean[grid.cells];
            Set<Long> houses=new HashSet<>();
            for(int i=0; i<count; ++i)
            {
                Parcel lot=new Parcel(grid,p.read("parcel",13),i,oldMask,newMask);
                checkGeo(houses.add(lot.house) && parcels.put(lot.name,lot)==null,"Duplicate parcel or building");
            }
            p.end();
        }

        void accessWith(boolean[] blocked)
        {
            for (int i=0; i<grid.cells; ++i)
                checkGeo(!newMask[i] || nav[i]!=0,"An occupied footprint crosses an impassable cell");
            for (int[] route : protectedRoutes)
                checkGeo(grid.connected(nav,route[0],blocked)[route[1]],
                    "A parcel or obstruction would close a protected route");
            boolean[] roadAccess=grid.connected(nav,access,blocked);
            for (Parcel lot : parcels.values())
                checkGeo(!oldMask[grid.index(lot.oldDoorX,lot.oldDoorZ)]
                    && roadAccess[grid.index(lot.newDoorX,lot.newDoorZ)],"Missing old doorway or unreachable new arrival");
        }
    }

    /** A private proposal at an original doorway. No receipts, home IDs,
     * player identities or inventory bytes leave the housing service. */
    public static final class ProposedDoor
    {
        public final int xCm,zCm;
        private ProposedDoor(Grid g, Parcel parcel)
        {
            xCm=g.x(parcel.newDoorX)+g.pitch/2;
            zCm=g.z(parcel.newDoorZ)+g.pitch/2;
        }
    }

    public static ProposedDoor proposedDoor(String id, obj_id station, obj_id player) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M496");
        location at=marker(rule,station,player);
        Policy p=new Policy(rule);
        p.local();
        Layout plan=new Layout(p);
        Grid g=plan.grid;
        int x=centimetres(at.x), z=centimetres(at.z);
        if (!g.inside(x,z,0)) return null;
        Parcel matched=null;
        for (Parcel lot : plan.parcels.values())
        {
            if (lot.owner!=player.getValue() || (x-g.west)/g.pitch!=lot.oldDoorX
                || (z-g.south)/g.pitch!=lot.oldDoorZ) continue;
            checkGeo(matched==null,"Use a distinct original doorway for each of this owner's homes");
            matched=lot;
        }
        if (matched==null) return null;
        obj_id home=obj_id.getObjId(matched.house);
        if (!geoHost(home) || !isObjectPersisted(home) || !isInWorld(home) || !player_structure.isPlayerStructure(home)
            || !player.equals(getOwner(home))) return null;
        location house=getLocation(home);
        if (house==null || !p.scene.equals(house.area) || isIdValid(house.cell)) return null;
        int hx=centimetres(house.x), hz=centimetres(house.z);
        if (hx<g.x(matched.oldColumn) || hx>=g.x(matched.oldColumn+matched.width)
            || hz<g.z(matched.oldRow) || hz>=g.z(matched.oldRow+matched.height)) return null;
        plan.accessWith(plan.newMask);
        return new ProposedDoor(g,matched);
    }

    public static final class Reconstruction
    {
        public final String release, previous, target;
        private final Map<String,Parcel> parcels;
        private final Map<String,String> inventories=new LinkedHashMap<>();
        private final Grid grid;

        private Reconstruction(Policy p, outpost_geography.Installed products, boolean[] unavailable, Occupancy[] existing)
        {
            release=p.seal; previous=p.base.value("base"); target=p.base.value("deployment");
            Layout plan=new Layout(p);
            grid=plan.grid;
            parcels=plan.parcels;
            checkGeo(products!=null && unavailable!=null && unavailable.length==grid.cells,
                "Bind native products and a complete dry buildable land and obstruction survey");
            products.verify(grid,grid.bed,plan.nav);
            checkGeo(existing!=null && existing.length==parcels.size(),"Each occupied lot requires a mapping");
            for (Occupancy current : existing)
            {
                checkGeo(current!=null && parcels.containsKey(current.parcel)
                    && inventories.put(current.parcel,current.inventory)==null,"Missing or repeated occupied parcel");
                parcels.get(current.parcel).match(p,current,false);
            }
            boolean[] blocked=unavailable.clone();
            for (int i=0; i<grid.cells; ++i)
            {
                checkGeo(!plan.newMask[i] || !blocked[i],"An occupied footprint is blocked or unsafe");
                blocked[i]|=plan.newMask[i];
            }
            plan.accessWith(blocked);
        }

        public Parcel[] mappings() { return parcels.values().toArray(new Parcel[parcels.size()]); }
    }

    public static Reconstruction rebuild(String id, outpost_geography.Installed products, boolean[] unavailable,
        Occupancy[] existing)
    {
        Entry rule = outpost_extension.require(id, "M496");
        return new Reconstruction(new Policy(rule),products,unavailable,existing);
    }

    public static final class Reclaim
    {
        public final String key;
        public final boolean newlyReserved, settled;
        public final Parcel mapping;
        private Reclaim(String key, Parcel mapping, boolean first, boolean done)
        {
            this.key=key; this.mapping=mapping; newlyReserved=first; settled=done;
        }
    }

    private static Reclaim reclaim(Policy p, obj_id owner, Reconstruction plan, String name, Occupancy placed)
        throws InterruptedException
    {
        p.local();
        location at=actorHere(owner);
        checkGeo(plan!=null && p.seal.equals(plan.release) && plan.parcels.containsKey(name),
            "Use the reviewed reconstruction for this release");
        Parcel lot=plan.parcels.get(name);
        checkGeo(owner.getValue()==lot.owner,"Only the original owner may reclaim this home");
        Grid g=plan.grid;
        int x=centimetres(at.x), z=centimetres(at.z);
        checkGeo(isInWorldCell(owner) && g.inside(x,z,0) && (x-g.west)/g.pitch==lot.newDoorX &&
            (z-g.south)/g.pitch==lot.newDoorZ && requireBed(at).dryAt(at.y),
            "Meet the owner at the surveyed exterior return");
        String[] prior=p.state(owner);
        String[] next;
        if (prior==null)
        {
            next=new String[plan.parcels.size()];
            Arrays.fill(next,"free");
        }
        else
        {
            checkGeo(prior.length==plan.parcels.size(),"Reconcile the stored lot registry");
            next=prior.clone();
        }
        String key=hashText(p.seal+"/"+name+"/"+lot.owner+"/"+lot.house+"/"+plan.inventories.get(name));
        String stored=next[lot.slot];
        boolean first="free".equals(stored), done=("done-"+key).equals(stored);
        checkGeo(first || done || ("reserved-"+key).equals(stored),"Reconcile this home's transfer and furnishings");
        if (placed!=null)
        {
            checkGeo(!first,"No reserved home transfer");
            lot.match(p,placed,true);
            obj_id home=obj_id.getObjId(lot.house);
            checkGeo(geoHost(home) && isObjectPersisted(home) && isInWorld(home) && player_structure.isPlayerStructure(home)
                && owner.equals(getOwner(home)) && placed.inventory.equals(plan.inventories.get(name)),
                "Await the same live player home, ownership and furnishings");
            location here=getLocation(home);
            checkGeo(here!=null && p.scene.equals(here.area),"The restored home is in another scene");
            int hx=centimetres(here.x), hz=centimetres(here.z);
            checkGeo(hx>=g.x(lot.newColumn) && hx<g.x(lot.newColumn+lot.width)
                && hz>=g.z(lot.newRow) && hz<g.z(lot.newRow+lot.height),"The restored home is outside its replacement lot");
            if (!done)
            {
                next[lot.slot]="done-"+key;
                p.save(owner,prior,next);
            }
            done=true;
        }
        else if (first)
        {
            next[lot.slot]="reserved-"+key;
            p.save(owner,prior,next);
        }
        return new Reclaim(key,lot,first,done);
    }

    public static Reclaim reserveReclaim(String id, obj_id owner, Reconstruction plan, String name)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M496");
        return reclaim(new Policy(rule),owner,plan,name,null);
    }

    public static Reclaim confirmReclaim(String id, obj_id owner, Reconstruction plan, Occupancy placed)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M496");
        checkGeo(placed!=null,"Read the placed home before settling");
        return reclaim(new Policy(rule),owner,plan,placed.parcel,placed);
    }
}
