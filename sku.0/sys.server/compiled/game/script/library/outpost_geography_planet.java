package script.library;

import java.util.HashSet;
import java.util.Set;
import script.location;
import script.obj_id;
import script.library.outpost_release.Entry;
import script.library.outpost_geography_travel.Address;

/** Release-scoped admission evidence for a surface, orbital scene and character
 * save migration mounted together. All visits are measured on the live actor. */
public final class outpost_geography_planet extends outpost_geography_data
{
    private outpost_geography_planet() {}

    /** Read the native mounted manifests, including content hashes, and the
     * active save schema and migration inventory. Never accept client input. */
    public static final class Mounted
    {
        private final String ground, orbit, save;
        public Mounted(byte[] surfaceInventory, byte[] orbitInventory, byte[] saveInventory)
        {
            ground=inventory(surfaceInventory); orbit=inventory(orbitInventory); save=inventory(saveInventory);
        }

        private static String inventory(byte[] bytes)
        {
            checkGeo(bytes!=null && bytes.length>0 && bytes.length<=16*1024*1024,"Missing or oversized loaded inventory");
            return sha(bytes);
        }
    }

    private static final class Boundary
    {
        final String[] products;
        final String sector;
        final int x,y,z,radius, rejoin, finish;
        final Address home;
        final Address[] route;

        Boundary(Policy p)
        {
            products=p.read("products",3);
            for (String h : products)
                checkGeo(h.matches("[0-9a-f]{64}"),"Invalid mounted manifest digest");
            home=new Address(p.read("origin",8));
            String[] r=p.read("orbit",5);
            sector=sceneName(r[0]); x=cm(r[1]); y=cm(r[2]); z=cm(r[3]); radius=size(r[4]);
            checkGeo(!p.scene.equals(home.scene) && !p.scene.equals(sector) && !home.scene.equals(sector),
                "Use an independent return world, orbital sector and new surface");
            Set<String> entries=new HashSet<>();
            for (String point : p.base.list("access")) entries.add(point);
            route=new Address[p.count("visits",1,64)];
            checkGeo(entries.size()==route.length,"Every published entry must appear on the itinerary");
            Set<Long> beacons=new HashSet<>(); beacons.add(home.marker);
            for(int i=0; i<route.length; ++i)
            {
                Address stop=new Address(p.read("visit",8));
                checkGeo(p.scene.equals(stop.scene) && entries.remove(stop.name+":"+stop.xCm+":"+stop.zCm)
                    && beacons.add(stop.marker),"Unknown or repeated settlement or resource stop");
                for (int j=0; j<i; ++j)
                    checkGeo(StrictMath.hypot(route[j].xCm-stop.xCm,route[j].zCm-stop.zCm)>
                        (double)route[j].radiusCm+stop.radiusCm,"Settlement arrival areas overlap");
                route[i]=stop;
            }
            p.end();
            // Index 0 origin, 1 orbit, 2..n+1 arrivals, n+2 rejoin at
            // last stop, n+3 orbit, n+4 final independent safe landing.
            rejoin=route.length+2; finish=rejoin+2;
        }

        void requireProducts(Mounted live)
        {
            checkGeo(live!=null && products[0].equals(live.ground) && products[1].equals(live.orbit)
                && products[2].equals(live.save),"Close settlement until ground, orbit and save revisions agree");
        }

        long inOrbit(obj_id player) throws InterruptedException
        {
            checkGeo(isSpaceScene() && sector.equals(getCurrentSceneName()),"Await the approved orbit");
            obj_id ship=space_transition.getContainingShip(player);
            checkGeo(geoHost(ship) && isInWorld(ship) && player.equals(getPilotId(ship))
                && player.equals(getOwner(ship)),"Require the observer piloting the owned ship");
            location at=getLocation(ship);
            checkGeo(at!=null && sector.equals(at.area) && StrictMath.hypot(
                StrictMath.hypot(centimetres(at.x)-x,centimetres(at.y)-y),centimetres(at.z)-z)<=radius,
                "Reach the orbital boundary in the approved sector");
            return ship.getValue();
        }
    }

    /** A local admission ticket can be restored from the original observer's
     * completed durable record. There is no network or string constructor. */
    public static final class Journey
    {
        public final int observed, total;
        public final Address escape;
        public final String receipt;
        private final String release;

        private Journey(Policy p, Boundary path, obj_id player, String[] row)
        {
            release=p.seal; escape=path.home; total=path.finish+1;
            checkGeo(row!=null && row.length==4 && row[0].equals(Long.toString(player.getValue())),
                "Missing or unrelated planetary survey");
            observed=(int)whole(row[1],1,total);
            whole(row[2],observed>1?1:0,Long.MAX_VALUE);
            whole(row[3],observed>=path.rejoin?1:0,Integer.MAX_VALUE);
            receipt=hashText(release+"/"+String.join("/",row));
        }
        public boolean returned() { return observed==total; }
    }

    /** Invoke after each real crossing or arrival, never from client-reported
     * coordinates. The observer's durable receipt fixes the sequence. */
    public static Journey visit(String id, obj_id observer, Mounted live, int index) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M500");
        Policy p=new Policy(rule);
        Boundary path=new Boundary(p);
        path.requireProducts(live);
        actorHere(observer);
        String[] prior=p.state(observer);
        int nextIndex=prior==null?0:new Journey(p,path,observer,prior).observed;
        checkGeo(index==nextIndex && index<=path.finish,"Use the next unobserved crossing");
        String[] next=prior==null?new String[]{Long.toString(observer.getValue()),"0","0","0"}:prior.clone();
        if (index==0 || index==path.finish)
            checkGeo(path.home.present(observer),"Observe departure and return at the independent safe port");
        else if (index==1 || index==path.finish-1)
        {
            String hull=Long.toString(path.inOrbit(observer));
            if (index==1) next[2]=hull;
            else checkGeo(hull.equals(next[2]),"Return through orbit in the original hull");
        }
        else
        {
            Address stop=path.route[Math.min(index,path.rejoin-1)-2];
            checkGeo(stop.present(observer),"Await the named exterior ground stop");
            if (index==path.rejoin-1)
                next[3]=Long.toString(galaxyMillis()/1000);
            if (index==path.rejoin)
            {
                int logged=getPlayerLastLoginTime(observer);
                checkGeo(logged>Long.parseLong(next[3]) && logged<=galaxyMillis()/1000,
                    "Require a new server login at the last stop after its recorded arrival");
            }
        }
        next[1]=Integer.toString(index+1);
        Journey result=new Journey(p,path,observer,next);
        p.save(observer,prior,next);
        return result;
    }

    public static Journey survey(String id, obj_id observer) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M500");
        Policy p=new Policy(rule);
        actorHere(observer);
        return new Journey(p,new Boundary(p),observer,p.state(observer));
    }

    /** Run at the independent departure port before ordinary transport,
     * access, capacity and account checks. This does not launch a player. */
    public static void admit(String id, obj_id player, Mounted live, Journey visited)
    {
        Entry rule = outpost_extension.require(id, "M500");
        Policy p=new Policy(rule);
        Boundary path=new Boundary(p);
        path.requireProducts(live);
        checkGeo(visited!=null && p.seal.equals(visited.release) && visited.returned()
            && path.home.present(player),"Settlement requires the completed trip and a live departure at the safe port");
    }

    /** Kept independent of the new products so a partial rollout cannot
     * remove the address needed by the existing rescue service. */
    public static Address fallback(String id)
    {
        Entry rule = outpost_extension.require(id, "M500");
        return new Boundary(new Policy(rule)).home;
    }
}
