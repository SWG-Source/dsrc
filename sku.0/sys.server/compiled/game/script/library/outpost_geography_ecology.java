package script.library;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import script.location;
import script.obj_id;
import script.library.outpost_release.Entry;

/** Outdoor movement, scatter and common ecology samples. */
public final strictfp class outpost_geography_ecology extends outpost_geography_grid
{
    private outpost_geography_ecology() {}

    public static final class Water
    {
        public final int surfaceCm, bedCm, depthCm;
        public final boolean swimming, requestedSwimming;
        Water(int level, int bed, boolean active, int enter, int leave)
        {
            surfaceCm=level; bedCm=bed; depthCm=Math.max(0,level-bed);
            swimming=active;
            requestedSwimming=active ? depthCm > leave : depthCm >= enter;
        }
    }

    /** One actual native reading. A state callback has no client observation,
     * so this type deliberately cannot substitute for a visual approval. */
    public static final class FordSample
    {
        public final int reviewedCm, nativeCm, bedCm, depthCm, enterCm, leaveCm;
        public final boolean swimming, levelMatches;

        private FordSample(obj_id mover, location at, int level, int enter, int leave)
        {
            reviewedCm=level; enterCm=enter; leaveCm=leave;
            outpost_clearance.Bed bed=requireBed(at);
            checkGeo(bed.water, "No water table at this crossing");
            nativeCm=centimetres(bed.surface);
            bedCm=centimetres(bed.height);
            depthCm=Math.max(0,nativeCm-bedCm);
            // The actor can swim at the surface. Depth is measured from the bed.
            levelMatches=level==nativeCm && bed.submerged==(bedCm<nativeCm);
            swimming=getState(mover,STATE_SWIMMING)!=0;
        }
    }

    private static FordSample sampleFord(Policy p, obj_id mover)
    {
        if (!p.scene.equals(getCurrentSceneName())) return null;
        checkGeo(geoHost(mover) && (isPlayer(mover) || isMob(mover)) && isInWorld(mover) && isInWorldCell(mover)
            && !isSpaceScene(), "Water movement needs a live outdoor traveler");
        location at = getLocation(mover);
        String[] box = p.read("water",5);
        int left=cm(box[0]), bottom=cm(box[1]), right=cm(box[2]), top=cm(box[3]), level=cm(box[4]);
        checkGeo(left/100f<right/100f && bottom/100f<top/100f,"Invalid river crossing bounds");
        if (at==null || !p.scene.equals(at.area) || !(at.x>=left/100f && at.x<right/100f
            && at.z>=bottom/100f && at.z<top/100f)) return null;
        int count = p.count("movers",1,64), enter = -1, leave = -1;
        Set<String> seen = new HashSet<>();
        String template = getTemplateName(mover);
        for (int i = 0; i < count; ++i)
        {
            String[] row = p.read("mover",3);
            int high = size(row[1]), low = (int)whole(row[2],0,high-1);
            checkGeo(row[0].matches("object/(?:[a-z0-9_]+/)+[a-z0-9_]+\\.iff")
                && row[0].length() <= 259 && seen.add(row[0]), "Expected a distinct traveler template");
            if (row[0].equals(template)) { enter=high; leave=low; }
        }
        p.end();
        return enter>0 ? new FordSample(mover,at,level,enter,leave) : null;
    }

    /** Read from a real swimming event on a signed player. Other scenes,
     * out-of-bounds samples and unrelated actor templates stay silent. */
    public static FordSample inspectFord(String id, obj_id player) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M477");
        outpost_extension.authorize(rule,player);
        checkGeo(hasScript(player,"outpost.world.geography_ford") &&
            id.equals(getStringObjVar(player,"outpost.geography.ford")),"Bind this ford to the enrolled traveler");
        if (!isPlayer(player) || !isPlayerConnected(player) || !isPlayerActive(player)
            || !isInWorldCell(player) || isIdValid(getMountId(player)) || isSpaceScene()) return null;
        actorHere(player);
        return sampleFord(new Policy(rule),player);
    }

    /** Read the engine's prior swimming state. The native mover owns the state transition. */
    public static Water water(String id, obj_id mover, int renderedLevelCm)
    {
        Entry rule = outpost_extension.require(id, "M477");
        FordSample sample=sampleFord(new Policy(rule),mover);
        checkGeo(sample!=null,"No approved swimming profile at this position");
        checkGeo(sample.levelMatches && sample.reviewedCm==renderedLevelCm,
            "Hold the old crossing until surface and movement agree");
        return new Water(sample.nativeCm,sample.bedCm,sample.swimming,sample.enterCm,sample.leaveCm);
    }

    /** Reuse the same center and radius for every LOD and the blocking trunk. */
    public static final class Tree
    {
        public final String tile, appearance;
        public final int xCm,yCm,zCm,radiusCm;
        private final String priority;
        Tree(String tile, String appearance, int x, int y, int z, int radius, String priority)
        {
            this.tile=tile; this.appearance=appearance;
            xCm=x; yCm=y; zCm=z; radiusCm=radius; this.priority=priority;
        }
    }

    private static int elevation(Grid g, int col, int row, int x, int z)
    {
        int a=g.vertex(col,row), b=a+1, c=a+g.width+1, d=c+1;
        double u=(x-g.x(col))/(double)g.pitch, v=(z-g.z(row))/(double)g.pitch;
        return (int)Math.round(u >= v
            ? g.bed[a]*(1-u)+g.bed[b]*(u-v)+g.bed[d]*v
            : g.bed[a]*(1-v)+g.bed[c]*(v-u)+g.bed[d]*u);
    }

    private static boolean clear(Grid g, int x, int z, int reach, int grade, boolean[] excluded)
    {
        if (!g.inside(x,z,reach)) return false;
        int left=(x-reach-g.west)/g.pitch, right=(x+reach-g.west)/g.pitch;
        int south=(z-reach-g.south)/g.pitch, north=(z+reach-g.south)/g.pitch;
        for (int r = south; r <= north; ++r)
            for (int c = left; c <= right; ++c)
            {
                int i=g.index(c,r);
                if (excluded[i] || !g.grade(g.bed,i,grade)) return false;
            }
        return true;
    }

    /** Generate globally across the whole tile group before distributing by owner. */
    public static Tree[] canopy(String id, boolean[] reservedCells)
    {
        Entry rule = outpost_extension.require(id, "M478");
        return generate(new Policy(rule),reservedCells,new HashSet<String>());
    }

    private static final class Planting
    {
        final Grid g;
        final String scene,seed,appearance;
        final int density,radius,spacing,margin,slope;

        Planting(Policy p, Set<String> details)
        {
            g=new Grid(p);
            String[] v=p.read("canopy",7);
            int count=p.count("details",1,16);
            for (String detail : p.read("lod",count))
                checkGeo(details.add(label(detail)),"Use a unique name for every native detail level");
            p.end();
            scene=p.scene; seed=label(v[0]); appearance=v[6];
            density=units(v[1]); radius=size(v[2]); spacing=size(v[3]);
            margin=(int)whole(v[4],0,LIMIT); slope=(int)whole(v[5],0,100000);
            checkGeo(spacing >= 2*radius && appearance.length() <= 259 &&
                appearance.matches("appearance/(?:[a-z0-9_]+/)*[a-z0-9_]+\\.(?:apt|lod|msh|sat)"),
                "Choose a native appearance and non-overlapping trunk spacing");
        }

        Tree candidate(int col, int row)
        {
            String hash=hashText(scene+"/"+seed+"/"+g.x(col)+"/"+g.z(row));
            if (Long.parseLong(hash.substring(0,8),16)%SCALE >= density) return null;
            int x=g.x(col)+(int)(Long.parseLong(hash.substring(8,16),16)%g.pitch);
            int z=g.z(row)+(int)(Long.parseLong(hash.substring(16,24),16)%g.pitch);
            return new Tree(g.tile[g.index(col,row)],appearance,x,elevation(g,col,row,x,z),z,radius,hash);
        }
    }

    /** A seed candidate is upstream of exclusions and spacing. This type
     * cannot be used as an observed trunk or installed collision record. */
    public static final class RootReading
    {
        public final int xCm,zCm,actualCm,plannedCm;
        public final boolean submerged;

        private RootReading(String scene, Tree tree)
        {
            xCm=tree.xCm; zCm=tree.zCm; plannedCm=tree.yCm;
            outpost_clearance.Bed bed=outpost_geography.nativeBed(scene,xCm,zCm);
            actualCm=centimetres(bed.height);
            submerged=bed.submerged;
        }
    }

    public static RootReading surveyRoot(String id, obj_id station, obj_id player) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M478");
        location at=marker(rule,station,player);
        Policy p=new Policy(rule);
        p.local();
        Planting plan=new Planting(p,new HashSet<String>());
        int cell=plan.g.markerCell(at);
        Tree tree=plan.candidate(cell%plan.g.width,cell/plan.g.width);
        return tree==null ? null : new RootReading(p.scene,tree);
    }

    private static Tree[] generate(Policy p, boolean[] reservedCells, Set<String> details)
    {
        Planting plan=new Planting(p,details);
        Grid g=plan.g;
        checkGeo(reservedCells != null && reservedCells.length == g.cells, "Supply every current trail, exclusion and obstacle");
        boolean[] excluded=reservedCells.clone();
        List<Tree> candidates = new ArrayList<>();
        for (int row = 0; row < g.height; ++row)
            for (int col = 0; col < g.width; ++col)
            {
                Tree tree=plan.candidate(col,row);
                if (tree!=null && clear(g,tree.xCm,tree.zCm,plan.radius+plan.margin,plan.slope,excluded))
                    candidates.add(tree);
            }
        Collections.sort(candidates,Comparator.comparing((Tree tree) -> tree.priority));
        List<Tree> accepted = new ArrayList<>();
        for (Tree tree : candidates)
        {
            boolean overlap = false;
            for (Tree prior : accepted)
            {
                long dx=tree.xCm-prior.xCm, dz=tree.zCm-prior.zCm;
                if (dx*dx+dz*dz < (long)plan.spacing*plan.spacing) { overlap=true; break; }
            }
            if (!overlap) accepted.add(tree);
        }
        return accepted.toArray(new Tree[0]);
    }

    /** A real native geometry observation for one tree. Report every instance
     * in the installed tile group, regardless of camera culling. */
    public static final class Trunk
    {
        public final String tile, appearance;
        public final int xCm, yCm, zCm, radiusCm;

        public Trunk(String tile, String rootAppearance, int xCm, int yCm, int zCm, int radiusCm)
        {
            this.tile=label(tile);
            appearance=rootAppearance;
            this.xCm=xCm; this.yCm=yCm; this.zCm=zCm; this.radiusCm=radiusCm;
        }
    }

    private static void verifyTrees(Tree[] expected, Trunk[] actual)
    {
        checkGeo(actual!=null && actual.length==expected.length, "Tree coverage changed between native products");
        Map<String,Tree> positions=new HashMap<>();
        for (Tree tree : expected) positions.put(tree.xCm+"/"+tree.zCm,tree);
        for (Trunk seen : actual)
        {
            checkGeo(seen!=null,"Incomplete trunk observation");
            Tree target=positions.remove(seen.xCm+"/"+seen.zCm);
            checkGeo(target!=null && target.tile.equals(seen.tile) && target.appearance.equals(seen.appearance)
                && target.yCm==seen.yCm && target.radiusCm==seen.radiusCm,
                "Tree owner, root appearance, position or collision radius changed");
        }
    }

    /** Require collision and each approved visible detail level to preserve
     * exactly one tree at each generated site, including shared tile edges. */
    public static void verifyCanopy(String id, boolean[] reservedCells, Trunk[] collision, Map<String,Trunk[]> rendered)
    {
        Entry rule = outpost_extension.require(id, "M478");
        Set<String> details=new HashSet<>();
        Tree[] expected=generate(new Policy(rule),reservedCells,details);
        checkGeo(rendered!=null && details.equals(rendered.keySet()), "Read every approved level of detail");
        verifyTrees(expected,collision);
        for (String level : details) verifyTrees(expected,rendered.get(level));
    }

    /** One observation from the authoritative regional ecology provider.
     * A site revision changes on any change to the source, active phase or
     * reported environmental conditions, even if a previous value returns. */
    public static final class HabitatSite
    {
        public final String scene,phase;
        public final long revision;
        public final int moisture;
        private final float x,z;

        public HabitatSite(location point, String activePhase, long sourceRevision, int moisture)
        {
            checkGeo(point!=null && !isIdValid(point.cell) && Float.isFinite(point.x) && Float.isFinite(point.z)
                && activePhase!=null && !activePhase.isEmpty() && sourceRevision>0 && moisture>=0 && moisture<=SCALE,
                "Require an outdoor site, active phase, current source revision and measured moisture");
            scene=sceneName(point.area);
            phase=activePhase;
            x=point.x; z=point.z;
            revision=sourceRevision;
            this.moisture=moisture;
        }

        private boolean same(HabitatSite other)
        {
            return other!=null && x==other.x && z==other.z && scene.equals(other.scene)
                && phase.equals(other.phase) && revision==other.revision && moisture==other.moisture;
        }
    }

    /** Computed policy output only. Installed native readbacks have a
     * separate type and must carry their own observed source identity. */
    public static final class Habitat
    {
        public final String release, primary;
        public final int xCm, zCm, altitudeCm, moisture;
        public final HabitatSite site;
        private final String[] ids;
        private final int[] weights;
        private Habitat(Policy p, HabitatSite site, int altitude, String[] names, long[] factors, long total, int best)
        {
            this.site=site;
            release=p.seal; primary=names[best]; xCm=centimetres(site.x); zCm=centimetres(site.z);
            altitudeCm=altitude; moisture=site.moisture;
            ids=names;
            weights=new int[names.length];
            int left=SCALE;
            for (int i=0; i<weights.length; ++i)
            {
                weights[i]=(int)(factors[i]*SCALE/total);
                left-=weights[i];
            }
            weights[best]+=left;
        }
        public String[] names() { return ids.clone(); }
        public int[] mixture() { return weights.clone(); }
    }

    private static int membership(int n, int lo, int peak, int hi)
    {
        checkGeo(lo < peak && peak < hi, "A habitat needs increasing low, peak and high values");
        if (n <= lo || n >= hi) return 0;
        return n <= peak ? (int)(((long)n-lo)*SCALE/(peak-lo)) : (int)(((long)hi-n)*SCALE/(hi-peak));
    }

    public static Habitat habitat(String id, HabitatSite site)
    {
        Entry rule = outpost_extension.require(id, "M480");
        Policy p = new Policy(rule);
        p.local();
        checkGeo(site!=null && p.scene.equals(site.scene) && p.base.value("phase").equals(site.phase)
            && !isSpaceScene(), "Unknown habitat site or inactive region phase");
        location position=new location(site.x,0f,site.z,site.scene);
        String[] bounds=p.base.list("bounds");
        checkGeo(position.x >= cm(bounds[0])/100f && position.z >= cm(bounds[1])/100f &&
            position.x < cm(bounds[2])/100f && position.z < cm(bounds[3])/100f, "Outside the approved habitat region");
        int altitude=centimetres(requireBed(position).height);
        int n=p.count("habitats",1,64), best=0;
        String[] names=new String[n];
        long[] factors=new long[n];
        long total=0;
        for (int i=0; i<n; ++i)
        {
            String[] r=p.read("habitat",7);
            names[i]=label(r[0]);
            checkGeo(i == 0 || names[i-1].compareTo(names[i]) < 0, "Use unique habitat IDs in ascending order");
            factors[i]=(long)membership(altitude,cm(r[1]),cm(r[2]),cm(r[3]))
                * membership(site.moisture,units(r[4]),units(r[5]),units(r[6]));
            total+=factors[i];
            if (factors[i] > factors[best]) best=i;
        }
        if (p.at < p.rows.length)
        {
            outpost_geography_habitat.manifest(p);
            checkGeo(site.revision==p.rule.number("revision"), "The survey belongs to another release");
        }
        p.end();
        checkGeo(total > 0, "No habitat covers this site. Keep the established boundary.");
        return new Habitat(p,site,altitude,names,factors,total,best);
    }

    public enum HabitatConsumer { MATERIAL, VEGETATION, SPAWNS, RESOURCES }

    /** Independent output of a native consumer. Use the source, weights
     * and release actually read from that service's installed data. */
    public static final class HabitatReading
    {
        private final HabitatConsumer consumer;
        private final HabitatSite site;
        private final String release,primary;
        private final int altitudeCm;
        private final String[] ids;
        private final int[] weights;

        public HabitatReading(HabitatConsumer consumer, HabitatSite site, String release, int altitudeCm,
            String primary, String[] ids, int[] weights)
        {
            checkGeo(consumer!=null && site!=null && release!=null && ids!=null && ids.length>0 && ids.length<=64
                && weights!=null && weights.length==ids.length, "Missing installed habitat evidence");
            this.consumer=consumer; this.site=site; this.release=release; this.altitudeCm=altitudeCm;
            this.primary=primary; this.ids=ids.clone(); this.weights=weights.clone();
        }
    }

    /** The trusted service holds its publication barrier across the read
     * and commit. Never substitute water height for moisture, or report
     * expected policy values in place of installed consumer observations. */
    public interface HabitatProvider
    {
        HabitatSite current() throws InterruptedException;
        HabitatReading read(HabitatConsumer consumer) throws InterruptedException;
    }

    public static void verifyHabitat(String id, HabitatProvider provider) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M480");
        checkedHabitat(rule,provider);
    }

    static Habitat checkedHabitat(Entry rule, HabitatProvider provider) throws InterruptedException
    {
        checkGeo(provider!=null, "No active ecology provider");
        Habitat expected=habitat(rule.id,provider.current());
        for (HabitatConsumer role : HabitatConsumer.values())
        {
            HabitatReading sample=provider.read(role);
            checkGeo(sample!=null && sample.consumer==role && expected.release.equals(sample.release)
                && expected.site.same(sample.site) && expected.altitudeCm==sample.altitudeCm
                && expected.primary.equals(sample.primary) && Arrays.equals(expected.ids,sample.ids)
                && Arrays.equals(expected.weights,sample.weights),
                "Keep the previous habitat until all consumers agree");
        }
        Habitat finalRead=habitat(rule.id,provider.current());
        checkGeo(expected.site.same(finalRead.site) && expected.release.equals(finalRead.release)
            && expected.altitudeCm==finalRead.altitudeCm, "Habitat source changed during verification");
        return finalRead;
    }
}
