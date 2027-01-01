package script.library;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import script.location;
import script.obj_id;
import script.library.outpost_release.Entry;

/** Absolute-time samples for a trusted renderer, movement adapter and service
 * controller. Nothing here changes the stock renderer or dispenses a reward. */
public final strictfp class outpost_geography_sky extends outpost_geography_data
{
    private outpost_geography_sky() {}
    private static final double TAU = 2.0 * StrictMath.PI;

    private static String lookup(String[] rows, String key)
    {
        for (String row : rows)
            if (row.startsWith(key+":")) return row.substring(key.length()+1);
        return null;
    }

    private static final class Clock
    {
        final String region, phase, light, surface, weather;
        final long epoch, now, day, solarTime, window;

        Clock(Policy p)
        {
            p.local();
            String[] row=p.read("clock",2);
            region=label(row[0]);
            epoch=outpost_world.epochMillis(row[1]);
            now=galaxyMillis();
            day=p.base.number("dayLength");
            checkGeo(epoch>=0 && now>=epoch && day>0, "Use an active phase-zero instant in whole-second milliseconds");
            solarTime=(now-epoch)%day;
            String[] tracks=outpost_world.conditions(p.base.id,region,p.base.value("deployment"),epoch);
            checkGeo(tracks!=null && now==galaxyMillis(), "Phase boundary changed during the observation");
            phase=tracks[0]; weather=tracks[1]; light=tracks[2]; surface=tracks[3];
            long began=now-solarTime;
            for (String part : p.base.list("calendar"))
            {
                if (part.startsWith(phase+":")) break;
                began+=Long.parseLong(part.substring(part.indexOf(':')+1));
            }
            // A fixed regional override is one continuous phase, not a new
            // opening at midnight.
            window=lookup(p.base.list("overrides"),region)==null ? began : epoch;
        }
    }

    public static final class Front
    {
        public final String phase, weather, release, region;
        public final long instantMs, windowMs;
        public final double centerXCm, centerZCm, errorCm;
        public final int innerCm, outerCm, peak, visibleIntensity, exposure;
        public final boolean tracked, withinBudget;
        private final long player;
        Front(Policy p, Clock time, long player, double x, double z, int inner, int outer, int peak,
              double error, int shown, int risk, boolean current, boolean trusted)
        {
            release=p.seal; phase=time.phase; weather=time.weather; instantMs=time.now; windowMs=time.window;
            region=time.region;
            this.player=player; centerXCm=x; centerZCm=z; innerCm=inner; outerCm=outer;
            this.peak=peak; errorCm=error; visibleIntensity=shown; exposure=risk;
            tracked=current; withinBudget=trusted;
        }
    }

    private static int falloff(int peak, double distance, int inner, int outer)
    {
        if (distance<=inner) return peak;
        if (distance>=outer) return 0;
        return (int)Math.floor(peak*(outer-distance)/(outer-inner));
    }

    /** Only the server retains the previously acknowledged sample. A joining
     * client receives visuals first, with no exposure or historical catch-up. */
    public static Front front(String id, obj_id player, Front acknowledged)
    {
        Entry rule = outpost_extension.require(id, "M482");
        Policy p=new Policy(rule);
        Clock time=new Clock(p);
        location actor=actorHere(player);
        String[] line=p.read("storm",6);
        String phase=label(line[0]);
        String weather=lookup(p.base.list("fronts"),phase);
        int inner=(int)whole(line[1],0,LIMIT-1), outer=(int)whole(line[2],inner+1,LIMIT);
        int peak=(int)whole(line[3],1,SCALE), lag=(int)whole(line[4],1000,Integer.MAX_VALUE);
        int tolerance=(int)whole(line[5],0,LIMIT);
        String fixed=lookup(p.base.list("overrides"),time.region);
        checkGeo(weather!=null && (fixed==null || fixed.equals(phase)), "Bind a weather front to a reachable phase");
        int count=p.count("track",2,256);
        int firstX=0, firstZ=0, x0=0, z0=0;
        long t0=-1;
        double x=0,z=0,speed=0;
        for (int i=0;i<count;i++)
        {
            String[] row=p.read("knot",3);
            long t=whole(row[0],t0+1,time.day);
            int nx=cm(row[1]), nz=cm(row[2]);
            if (i==0)
            {
                checkGeo(t==0, "The storm track must start at phase zero");
                firstX=nx; firstZ=nz;
            }
            else
            {
                speed=Math.max(speed,StrictMath.hypot(nx-x0,nz-z0)/(t-t0));
                if (time.solarTime>=t0 && time.solarTime<t)
                {
                    double f=(time.solarTime-t0)/(double)(t-t0);
                    x=x0+f*(nx-x0); z=z0+f*(nz-z0);
                }
            }
            t0=t; x0=nx; z0=nz;
        }
        p.end();
        checkGeo(t0==time.day && x0==firstX && z0==firstZ, "Close the front track at the approved day boundary");
        boolean outdoors=isInWorldCell(player) && outpost_systems.atRegion(player,new String[]{time.region});
        boolean current=outdoors && time.phase.equals(phase) && weather.equals(time.weather);
        double distance=StrictMath.hypot(actor.x*100.0-x,actor.z*100.0-z);
        boolean confirmed=current && acknowledged!=null && acknowledged.tracked && acknowledged.player==player.getValue() &&
            p.seal.equals(acknowledged.release) && time.window==acknowledged.windowMs &&
            time.now>=acknowledged.instantMs && time.phase.equals(acknowledged.phase);
        long age=confirmed ? time.now-acknowledged.instantMs+1000 : Long.MAX_VALUE;
        double error=confirmed ? speed*age : -1;
        boolean trusted=confirmed && age<=lag && error<=tolerance && galaxyMillis()==time.now;
        int shown=current ? falloff(peak,distance,inner,outer) : 0;
        int risk=trusted ? falloff(peak,distance+error,inner,outer) : 0;
        return new Front(p,time,player.getValue(),x,z,inner,outer,peak,error,shown,risk,current,trusted);
    }

    public static final class Sunlight
    {
        public final String phase, light, release, region;
        public final long instantMs;
        public final double sunX,sunY,sunZ,occulterX,occulterY,occulterZ;
        public final int coverage, ambient;
        Sunlight(Policy p, Clock t, double[] sun, double[] moon, int coverage, int ambient)
        {
            phase=t.phase; light=t.light; release=p.seal; instantMs=t.now; region=t.region;
            sunX=sun[0]; sunY=sun[1]; sunZ=sun[2];
            occulterX=moon[0]; occulterY=moon[1]; occulterZ=moon[2];
            this.coverage=coverage; this.ambient=ambient;
        }
    }

    private static double[] orbit(long elapsed, long period, int phase, int tilt)
    {
        double angle=TAU*((elapsed%period)/(double)period + phase/360000.0);
        double inc=TAU*tilt/360000.0;
        double altitude=StrictMath.sin(angle);
        return new double[] {StrictMath.cos(angle),altitude*StrictMath.cos(inc),altitude*StrictMath.sin(inc)};
    }

    private static double arc(double value)
    {
        return StrictMath.acos(Math.max(-1,Math.min(1,value)));
    }

    // Lens area for two discs on the local sky plane. Diameters and
    // separation use the same angular unit. Handle full containment first.
    private static double covered(double sun, double moon, double d)
    {
        if (d>=sun+moon) return 0;
        if (d<=Math.abs(sun-moon)) return Math.min(1,moon*moon/(sun*sun));
        double a=arc((d*d+sun*sun-moon*moon)/(2*d*sun));
        double b=arc((d*d+moon*moon-sun*sun)/(2*d*moon));
        double area=sun*sun*a+moon*moon*b-
            0.5*StrictMath.sqrt(Math.max(0,(-d+sun+moon)*(d+sun-moon)*(d-sun+moon)*(d+sun+moon)));
        return Math.max(0,Math.min(1,area/(StrictMath.PI*sun*sun)));
    }

    public static Sunlight eclipse(String id)
    {
        Entry rule = outpost_extension.require(id, "M484");
        Policy p=new Policy(rule);
        Clock t=new Clock(p);
        String[] s=p.read("sun",3), m=p.read("moon",4), a=p.read("ambient",2);
        p.end();
        int sunRadius=(int)whole(s[0],1,89999), moonRadius=(int)whole(m[0],1,89999);
        long period=whole(m[3],1000,2147483647000L);
        checkGeo(period%1000==0, "Use a whole-second orbital period");
        int floor=(int)whole(a[0],1,SCALE), day=(int)whole(a[1],floor,SCALE);
        double[] sun=orbit(t.now-t.epoch,t.day,(int)whole(s[1],0,359999),(int)whole(s[2],-90000,90000));
        double[] moon=orbit(t.now-t.epoch,period,(int)whole(m[1],0,359999),(int)whole(m[2],-90000,90000));
        double d=arc(sun[0]*moon[0]+sun[1]*moon[1]+sun[2]*moon[2])*360000.0/TAU;
        double cover=sun[1]>0 && moon[1]>0 ? covered(sunRadius,moonRadius,d) : 0;
        int ambient=floor+(int)Math.round((day-floor)*Math.max(0,sun[1])*(1-cover));
        return new Sunlight(p,t,sun,moon,(int)Math.round(cover*SCALE),ambient);
    }

    public static final class Market
    {
        public final String release, phase, light, windowKey, region;
        public final long anchorMs, periodMs, sampleMs;
        public final boolean open, firstOpening, clockHeld;
        Market(Policy p, Clock t, long began, long sampled, String phase, String light,
               boolean open, boolean opened, boolean held)
        {
            release=p.seal; this.phase=phase; this.light=light; region=t.region;
            anchorMs=t.epoch; periodMs=t.day; sampleMs=sampled;
            windowKey=hashText(p.seal+"/"+began);
            this.open=open; firstOpening=opened; clockHeld=held;
        }
    }

    /** Only one serialized market host owns a crossing. A sale is a separate
     * native transaction keyed by window and customer, never this callback. */
    public static Market solarClock(String id, obj_id controller) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M485");
        return market(rule,controller,true);
    }

    public static final class Schedule
    {
        public final String phase, region;
        public final boolean scheduled, clockHeld;
        private Schedule(Market reading)
        {
            phase=reading.phase; region=reading.region;
            scheduled=reading.open; clockHeld=reading.clockHeld;
        }
    }

    /** A public schedule inquiry cannot consume an opening or authorize commerce. */
    public static Schedule marketSchedule(String id, obj_id controller) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M485");
        return new Schedule(market(rule,controller,false));
    }

    private static Market market(Entry rule, obj_id controller, boolean advance) throws InterruptedException
    {
        Policy p=new Policy(rule);
        Clock t=new Clock(p);
        String[] row=p.read("market",2);
        p.end();
        checkGeo(geoHost(controller) && controller.getValue()==whole(row[0],1,Long.MAX_VALUE)
            && outpost_systems.atRegion(controller,new String[]{t.region}), "Wrong market controller or region");
        String on=lookup(p.base.list("consumers"),label(row[1]));
        String fixed=lookup(p.base.list("overrides"),t.region);
        checkGeo(on!=null && (fixed==null || fixed.equals(on)), "Unregistered or unavailable local service");
        String[] old=p.state(controller);
        long last=-1;
        if (old!=null)
        {
            checkGeo(old.length==3, "Reconcile the market clock");
            last=whole(old[0],t.epoch,2147483647000L);
            checkGeo(old[2].equals(lookup(p.base.list("lighting"),old[1])), "Unrecognized prior lighting");
            if (last>t.window)
                return new Market(p,t,last,last,old[1],old[2],false,false,true);
            if (last==t.window)
                checkGeo(old[1].equals(t.phase) && old[2].equals(t.light), "Reconcile conflicting phase data");
        }
        boolean open=on.equals(t.phase);
        checkGeo(galaxyMillis()==t.now,"Resample market hours at the current clock");
        if (advance && last<t.window) p.save(controller,old,Long.toString(t.window),t.phase,t.light);
        return new Market(p,t,t.window,t.now,t.phase,t.light,open,advance && open && last<t.window,false);
    }

    private static final class Lake
    {
        final int west,south,pitch,width,height,level,margin,east,north;
        final long controller;
        final boolean frozen;
        final String[] names;
        final int[] x,z;

        Lake(Policy p, Clock t)
        {
            String[] row=p.read("lake",8);
            controller=whole(row[0],1,Long.MAX_VALUE);
            west=cm(row[1]); south=cm(row[2]);
            pitch=(int)whole(row[3],1,1000000);
            width=(int)whole(row[4],1,32); height=(int)whole(row[5],1,32);
            level=cm(row[6]); margin=size(row[7]);
            east=west+width*pitch; north=south+height*pitch;
            checkGeo(east<=LIMIT && north<=LIMIT && margin<=pitch, "Invalid lake dimensions or shore clearance");
            String[] phases=p.base.list("calendar");
            checkGeo(lookup(p.base.list("overrides"),t.region)==null, "A lake needs a seasonal clock");
            int seasons=p.count("frozen",1,phases.length-1);
            Set<String> ice=new HashSet<>();
            for (String name : p.read("phases",seasons))
                checkGeo(lookup(phases,name)!=null && ice.add(name), "Select distinct approved frozen phases");
            frozen=ice.contains(t.phase);
            int count=p.count("shores",1,32);
            names=new String[count]; x=new int[count]; z=new int[count];
            for (int i=0;i<count;i++)
            {
                String[] shore=p.read("shore",3);
                names[i]=label(shore[0]); x[i]=cm(shore[1]); z[i]=cm(shore[2]);
                checkGeo((i==0 || names[i-1].compareTo(names[i])<0) && !within(x[i],z[i]),
                    "Use distinct ordered dry shore names clear of the thaw zone");
            }
            p.end();
        }
        // Only the actual ice footprint is eligible for a return. The
        // surrounding clearance margin is a barrier while layers change.
        boolean onLake(location saved)
        {
            return saved.x>=west/100f && saved.x<east/100f
                && saved.z>=south/100f && saved.z<north/100f;
        }
        boolean within(double x,double z)
        {
            return x>=west-margin && x<east+margin && z>=south-margin && z<north+margin;
        }
        location dry(int i)
        {
            location at=new location(x[i]/100f,0,z[i]/100f,getCurrentSceneName());
            float r=margin/100f;
            outpost_clearance.Bed bank=outpost_clearance.bed(at,r);
            if (bank==null || bank.submerged) return null;
            at.y=bank.height;
            if (!outpost_clearance.standing(at,r) || getCollidesWithObject(at,r)) return null;
            return at;
        }
        location nearest(location point)
        {
            location choice=null;
            double distance=Double.POSITIVE_INFINITY;
            for (int i=0;i<x.length;i++)
            {
                location candidate=dry(i);
                if (candidate==null) continue;
                double d=StrictMath.hypot(candidate.x-point.x,candidate.z-point.z);
                if (d<distance) { distance=d; choice=candidate; }
            }
            checkGeo(choice!=null, "No clear shore. Keep the old collision and freeze new admissions.");
            return choice;
        }
    }

    /** Read-only guidance from the installed controller. The arrival code must
     * still verify current collision and clearance for the specific traveler. */
    public static location nearestShore(String id, obj_id controller, obj_id player) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M483");
        outpost_extension.authorize(rule,controller);
        Policy p=new Policy(rule);
        Clock time=new Clock(p);
        Lake lake=new Lake(p,time);
        checkGeo(controller.getValue()==lake.controller && isInWorldCell(player)
            && outpost_systems.atRegion(controller,new String[]{time.region})
            && outpost_systems.atRegion(player,new String[]{time.region}),"Use the local lake controller");
        location shore=lake.nearest(actorHere(player));
        checkGeo(galaxyMillis()==time.now,"The shore survey is no longer current");
        return shore;
    }

    /** Before movement or saved-position restoration. The trusted save loader
     * supplies the actual old position. This is never a destination request. */
    public static location thawReturn(String id, obj_id player, location saved) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M483");
        outpost_extension.authorize(rule,player);
        Policy p=new Policy(rule);
        Clock time=new Clock(p);
        Lake lake=new Lake(p,time);
        checkGeo(isPlayer(player) && saved!=null && p.scene.equals(saved.area) && isIdNull(saved.cell)
            && Float.isFinite(saved.x) && Float.isFinite(saved.y) && Float.isFinite(saved.z),
            "Use the authoritative exterior return address");
        checkGeo(!lake.frozen && lake.onLake(saved), "This address does not need a thaw relocation");
        float radius=getObjectCollisionRadius(player);
        checkGeo(radius>0 && radius<=lake.margin/100f, "Player clearance exceeds the surveyed shore");
        outpost_clearance.Bed column=requireBed(saved);
        checkGeo(column.submerged && centimetres(column.surface)==lake.level
            && Math.abs((double)saved.y-lake.level/100f)<=radius,
            "Match the saved ice surface to the thawed water column before relocating");
        location returnPoint=lake.nearest(saved);
        checkGeo(galaxyMillis()==time.now,"Resample the current season before restoring the player");
        return returnPoint;
    }

    /** Verify all staged cell observations before admitting the season.
     * Keep the engine's admission barrier through the atomic layer change. */
    public static void verifySeason(String id, obj_id controller, String renderedSurface, int renderedHeightCm,
                                    int[] waterDepthCm, boolean[] solidIce) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M483");
        outpost_extension.authorize(rule,controller);
        Policy p=new Policy(rule);
        Clock t=new Clock(p);
        Lake lake=new Lake(p,t);
        int count=lake.width*lake.height;
        checkGeo(controller.getValue()==lake.controller && outpost_systems.atRegion(controller,new String[]{t.region})
            && t.surface.equals(renderedSurface)
            && lake.level==renderedHeightCm && waterDepthCm!=null && waterDepthCm.length==count &&
            solidIce!=null && solidIce.length==count, "Missing seasonal products");
        for (int i=0;i<count;i++)
        {
            float x=(lake.west+lake.pitch*((i%lake.width)+0.5f))/100f;
            float z=(lake.south+lake.pitch*((i/lake.width)+0.5f))/100f;
            location at=new location(x,0,z,p.scene);
            outpost_clearance.Bed bed=requireBed(at);
            int depth=lake.level-centimetres(bed.height);
            checkGeo(bed.submerged && depth>0 && lake.level==centimetres(bed.surface) &&
                waterDepthCm[i]==depth && solidIce[i]==lake.frozen,
                "Seasonal movement and water must agree on every cell");
        }
        if (!lake.frozen)
        {
            location center=new location((lake.west+lake.east)/200f,lake.level/100f,
                (lake.south+lake.north)/200f,p.scene);
            lake.nearest(center);
            float range=(float)(StrictMath.hypot(lake.east-lake.west+2*lake.margin,
                lake.north-lake.south+2*lake.margin)/200.0);
            obj_id[] nearby=getAllPlayers(center,Math.nextUp(range));
            checkGeo(nearby!=null,"Resolve player presence before opening the lake");
            for (obj_id player : nearby)
            {
                location at=actorHere(player);
                checkGeo(isIdValid(at.cell) || !lake.within(at.x*100.0,at.z*100.0),
                    "Relocate the remaining player before dropping ice collision");
            }
        }
        checkGeo(galaxyMillis()==t.now,"Season changed during the observation. Recheck the current products.");
    }
}
