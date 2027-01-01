package script.library;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import script.location;
import script.obj_id;
import script.library.outpost_release.Entry;

/**
 * Persistent transfer receipts. Only a native travel handler may request a
 * move. This layer never invents a ship, authorizes a fare or calls warpPlayer.
 */
public final class outpost_geography_travel extends outpost_geography_data
{
    private outpost_geography_travel() {}

    public static final class Address
    {
        public final String name, scene, layer;
        public final long marker;
        public final int xCm, yCm, zCm, radiusCm;
        Address(String[] row)
        {
            name=label(row[0]); scene=sceneName(row[1]); layer=label(row[2]);
            marker=whole(row[3],1,Long.MAX_VALUE);
            xCm=cm(row[4]); yCm=cm(row[5]); zCm=cm(row[6]); radiusCm=size(row[7]);
        }

        public location point() { return new location(xCm/100f,yCm/100f,zCm/100f,scene); }

        boolean present(obj_id player)
        {
            if (!scene.equals(getCurrentSceneName()) || isSpaceScene() || !isInWorldCell(player)) return false;
            obj_id station=obj_id.getObjId(marker);
            if (!geoHost(station) || !isInWorld(station) || !isInWorldCell(station) ||
                !isObjectPersisted(station) || isMob(station)) return false;
            location expected=point(), at=actorHere(player), beacon=getLocation(station);
            if (beacon==null || !scene.equals(beacon.area)) return false;
            outpost_clearance.Bed bed=outpost_clearance.bed(expected,0f);
            if (bed==null || !bed.dryAt(expected.y) || centimetres(bed.height)!=yCm) return false;
            double range=radiusCm/100.0;
            return distance(at,expected)<=range && distance(beacon,expected)<=range && canSee(player,station);
        }

        private double distance(location a, location b)
        {
            return StrictMath.hypot(StrictMath.hypot(a.x-b.x,a.z-b.z),a.y-b.y);
        }
    }

    public static final class Transfer
    {
        public final long serial;
        public final String release, stage, reservation;
        public final Address origin, destination, lastConfirmed;
        Transfer(Policy p, long player, String[] row, Address from, Address to)
        {
            stage=row[0]; serial=whole(row[1],1,Long.MAX_VALUE); release=p.seal;
            origin=from; destination=to;
            lastConfirmed="arrived".equals(stage) ? destination : origin;
            reservation=hashText(p.seal+"/"+player+"/"+serial);
        }
    }

    private static long nextSerial(String[] state)
    {
        if (state==null) return 1;
        checkGeo(state.length>=4 && ("arrived".equals(state[0]) || "returned".equals(state[0])),
            "Another journey is already open. Read its recovery address.");
        return Math.addExact(whole(state[1],1,Long.MAX_VALUE),1L);
    }

    private static final class Flight
    {
        final String orbit;
        final Address a,b;
        Flight(Policy p)
        {
            orbit=sceneName(p.read("sector",1)[0]);
            a=new Address(p.read("pad",8));
            b=new Address(p.read("pad",8));
            p.end();
            checkGeo(p.scene.equals(a.scene) && !a.scene.equals(b.scene) && !a.name.equals(b.name) &&
                !orbit.equals(a.scene) && !orbit.equals(b.scene) && a.marker!=b.marker,
                "Use two distinct surface scenes and one shared orbital sector");
        }
        Address other(Address from) { return from==a ? b : a; }

        Transfer read(Policy p, obj_id player, String[] row)
        {
            checkGeo(row!=null && row.length==8 && Long.toString(player.getValue()).equals(row[7]) &&
                among(new String[]{"launch","orbit","arrived","returned"},row[0]),"No usable flight receipt");
            Address origin=a.name.equals(row[2]) ? a : b;
            checkGeo(origin.name.equals(row[2]) && other(origin).name.equals(row[3]), "Changed flight endpoints");
            for (int i=4;i<7;i++) whole(row[i],1,Long.MAX_VALUE);
            return new Transfer(p,player.getValue(),row,origin,other(origin));
        }
    }

    private static void packed(obj_id pilot, obj_id device, obj_id ship) throws InterruptedException
    {
        checkGeo(geoHost(pilot) && isPlayer(pilot) && geoHost(device) && geoHost(ship)
            && isGameObjectTypeOf(getGameObjectType(ship),GOT_ship) && pilot.equals(getOwner(ship))
            && device.equals(getContainedBy(ship)) && ship.equals(space_transition.getShipFromShipControlDevice(device)),
            "Reconcile the original pilot, hull and device");
        obj_id pad=utils.getPlayerDatapad(pilot);
        obj_id[] contents=getContents(device);
        checkGeo(geoHost(pad) && pad.equals(getContainedBy(device)) && pilot.equals(getContainedBy(pad))
            && (!isIdValid(getOwner(device)) || pilot.equals(getOwner(device)))
            && contents!=null && contents.length==1 && ship.equals(contents[0]),"Only the original packed ship may settle this flight");
    }

    /** Stock invitations, pilot eligibility and acceptance must already have
     * succeeded. Call once on each actual traveler while the ship is packed. */
    public static Transfer departMoon(String id, obj_id player, obj_id pilot, obj_id device, obj_id ship)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M495");
        Policy p=new Policy(rule);
        Flight trip=new Flight(p);
        String[] old=p.state(player);
        if (old!=null) trip.read(p,player,old);
        long serial=nextSerial(old);
        packed(pilot,device,ship);
        Address from=trip.a.scene.equals(getCurrentSceneName()) ? trip.a : trip.b;
        obj_id group=getGroupObject(player);
        checkGeo(from.present(player) && from.present(pilot) &&
            (player.equals(pilot) || (isIdValid(group) && group.equals(getGroupObject(pilot)))),
            "Board only with the accepted group at the original port");
        String[] row={"launch",Long.toString(serial),from.name,trip.other(from).name,
            Long.toString(pilot.getValue()),Long.toString(device.getValue()),Long.toString(ship.getValue()),
            Long.toString(player.getValue())};
        p.save(player,old,row);
        return trip.read(p,player,row);
    }

    /** Actual presence on the same hull in the signed sector unlocks the second surface. */
    public static Transfer observeOrbit(String id, obj_id player, long serial) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M495");
        Policy p=new Policy(rule);
        Flight trip=new Flight(p);
        String[] row=p.state(player);
        Transfer receipt=trip.read(p,player,row);
        checkGeo(serial==receipt.serial && ("launch".equals(receipt.stage) || "orbit".equals(receipt.stage))
            && isSpaceScene() && trip.orbit.equals(getCurrentSceneName()), "No pending flight in this sector");
        actorHere(player);
        obj_id ship=space_transition.getContainingShip(player);
        obj_id pilot=obj_id.getObjId(Long.parseLong(row[4]));
        checkGeo(geoHost(ship) && ship.getValue()==Long.parseLong(row[6]) && pilot.equals(getPilotId(ship))
            && pilot.equals(getOwner(ship)), "The original flight is unavailable");
        if ("orbit".equals(receipt.stage)) return receipt;
        String[] next=row.clone(); next[0]="orbit";
        p.save(player,row,next);
        return trip.read(p,player,next);
    }

    public static Transfer recoverMoon(String id, obj_id player) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M495");
        Policy p=new Policy(rule);
        Flight trip=new Flight(p);
        String[] prior=p.state(player);
        return prior==null ? null : trip.read(p,player,prior);
    }

    /** On the signed surface marker, never on an arbitrary space terminal. */
    public static Address moonDestination(String id, obj_id station, obj_id player) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M495");
        outpost_extension.authorize(rule,station);
        Flight trip=new Flight(new Policy(rule));
        Address here=station.getValue()==trip.a.marker ? trip.a : trip.b;
        checkGeo(here.marker==station.getValue() && here.present(player),"Visit the signed departure marker");
        return trip.other(here);
    }

    /** A rejected trip can settle only at its original surveyed landing.
     * Never produce a replacement ship if packing or handoff is incomplete. */
    public static Transfer settleMoon(String id, obj_id player, long serial) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M495");
        Policy p=new Policy(rule);
        Flight trip=new Flight(p);
        String[] row=p.state(player);
        Transfer receipt=trip.read(p,player,row);
        checkGeo(serial==receipt.serial, "Stale landing acknowledgement");
        if ("returned".equals(receipt.stage) || "arrived".equals(receipt.stage)) return receipt;
        packed(obj_id.getObjId(Long.parseLong(row[4])),obj_id.getObjId(Long.parseLong(row[5])),
            obj_id.getObjId(Long.parseLong(row[6])));
        String[] next=row.clone();
        if ("orbit".equals(receipt.stage) && receipt.destination.present(player)) next[0]="arrived";
        else
        {
            checkGeo(receipt.origin.present(player), "Hold the original surface until a landing is acknowledged");
            next[0]="returned";
        }
        p.save(player,row,next);
        return trip.read(p,player,next);
    }

    private static final class Layer
    {
        final Address stop;
        final int west,south,east,north;
        Layer(String[] bounds, Address stop)
        {
            this.stop=stop;
            west=cm(bounds[0]); south=cm(bounds[1]); east=cm(bounds[2]); north=cm(bounds[3]);
            checkGeo(west<east && south<north && contains(stop.xCm,stop.zCm), "Station must be inside its address region");
        }
        boolean contains(int x,int z) { return x>=west && x<east && z>=south && z<north; }
        boolean overlaps(Layer b)
        {
            return west<b.east && south<b.north && east>b.west && north>b.south;
        }
    }

    private static final class Lift
    {
        final Map<String,Layer> stops=new HashMap<>();
        final Set<String> links=new HashSet<>();
        Lift(Policy p)
        {
            int count=p.count("stations",2,64);
            Set<Long> ids=new HashSet<>();
            boolean primary=false;
            for (int i=0;i<count;i++)
            {
                Address stop=new Address(p.read("station",8));
                Layer layer=new Layer(p.read("bounds",4),stop);
                for (Layer other : stops.values())
                {
                    checkGeo(!other.stop.layer.equals(stop.layer) || !layer.overlaps(other), "Ambiguous layered address");
                    checkGeo(!other.stop.scene.equals(stop.scene) || StrictMath.hypot(other.stop.xCm-stop.xCm,
                        other.stop.zCm-stop.zCm) > (long)other.stop.radiusCm+stop.radiusCm, "Overlapping station arrivals");
                }
                checkGeo(stops.put(stop.name,layer)==null && ids.add(stop.marker), "Duplicate lift station");
                if (p.scene.equals(stop.scene)) primary=true;
            }
            checkGeo(primary,"Include the surface scene in the lift network");
            int edges=p.count("lifts",1,256);
            Set<String> covered=new HashSet<>();
            for (int i=0;i<edges;i++)
            {
                String[] r=p.read("lift",2);
                Layer a=stops.get(r[0]),b=stops.get(r[1]);
                checkGeo(a!=null && b!=null && !a.stop.layer.equals(b.stop.layer) && !a.stop.scene.equals(b.stop.scene)
                    && links.add(r[0]+"/"+r[1]) && links.add(r[1]+"/"+r[0]), "A lift must join two distinct approved layers");
                covered.addAll(Arrays.asList(r));
            }
            p.end();
            checkGeo(covered.size()==count,"Every approved station needs a return route");
        }

        Address resolve(String layer,int x,int z)
        {
            for (Layer stop : stops.values())
                if (stop.stop.layer.equals(layer) && stop.contains(x,z)) return stop.stop;
            throw new IllegalArgumentException("No surveyed arrival for this position and layer");
        }

        Transfer read(Policy p, obj_id actor, String[] row)
        {
            checkGeo(row!=null && row.length==5 && Long.toString(actor.getValue()).equals(row[4])
                && among(new String[]{"reserved","arrived","returned"},row[0])
                && links.contains(row[2]+"/"+row[3]),"Missing lift record");
            return new Transfer(p,actor.getValue(),row,stops.get(row[2]).stop,stops.get(row[3]).stop);
        }
    }

    public static Address address(String id, String layer, int xCm, int zCm)
    {
        Entry rule = outpost_extension.require(id, "M498");
        return new Lift(new Policy(rule)).resolve(layer,xCm,zCm);
    }

    public static Transfer reserveLift(String id, obj_id player, String requestedLayer, int xCm, int zCm)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M498");
        Policy p=new Policy(rule);
        Lift lift=new Lift(p);
        String[] prior=p.state(player);
        if (prior!=null) lift.read(p,player,prior);
        long serial=nextSerial(prior);
        Address to=lift.resolve(requestedLayer,xCm,zCm), from=null;
        for (Layer layer : lift.stops.values())
            if (lift.links.contains(layer.stop.name+"/"+to.name) && layer.stop.present(player))
            {
                checkGeo(from==null,"Ambiguous departure");
                from=layer.stop;
            }
        checkGeo(from!=null && !isIdValid(getMountId(player)) && !combat.isInCombat(player),
            "Use an approved lift from the original station on foot and out of combat");
        String[] next={"reserved",Long.toString(serial),from.name,to.name,Long.toString(player.getValue())};
        p.save(player,prior,next);
        return lift.read(p,player,next);
    }

    public static Transfer recoverLift(String id, obj_id player) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M498");
        Policy p=new Policy(rule);
        Lift lift=new Lift(p);
        String[] prior=p.state(player);
        return prior==null ? null : lift.read(p,player,prior);
    }

    public static Address[] liftDestinations(String id, obj_id station, obj_id player) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M498");
        outpost_extension.authorize(rule,station);
        Lift lift=new Lift(new Policy(rule));
        java.util.TreeMap<String,Address> destinations=new java.util.TreeMap<>();
        for (Layer here : lift.stops.values())
            if (here.stop.marker==station.getValue() && here.stop.present(player))
                for (Layer there : lift.stops.values())
                    if (lift.links.contains(here.stop.name+"/"+there.stop.name))
                        destinations.put(there.stop.name,there.stop);
        checkGeo(!destinations.isEmpty(),"Visit the signed lift marker");
        return destinations.values().toArray(new Address[0]);
    }

    public static Transfer settleLift(String id, obj_id player, long serial) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M498");
        Policy p=new Policy(rule);
        Lift lift=new Lift(p);
        String[] prior=p.state(player);
        Transfer receipt=lift.read(p,player,prior);
        checkGeo(serial==receipt.serial, "Stale lift acknowledgement");
        if (!"reserved".equals(receipt.stage)) return receipt;
        String[] next=prior.clone();
        if (receipt.destination.present(player)) next[0]="arrived";
        else
        {
            checkGeo(receipt.origin.present(player), "Recover the prior station before releasing the reservation");
            next[0]="returned";
        }
        p.save(player,prior,next);
        return lift.read(p,player,next);
    }
}
