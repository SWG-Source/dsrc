package script.library;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import script.location;
import script.obj_id;
import script.library.outpost_release.Entry;

/** Server geography and native terrain build hooks. Units are signed centimetres. */
public final strictfp class outpost_geography extends outpost_geography_grid
{
    private outpost_geography() {}

    /** Both visual and collision builders consume this single vertex lattice. */
    public static final class Surface
    {
        public final String release;
        public final int x, z, pitch, width, height;
        private final int[] heights, faces;
        private final byte[] edges;
        private final String[] tile;
        Surface(Policy p, Grid g, int[] heights, byte[] edges)
        {
            release = p.seal;
            x = g.west; z = g.south; pitch = g.pitch; width = g.width; height = g.height;
            this.heights = heights.clone();
            this.edges = edges.clone();
            faces = g.triangles();
            tile = g.tile.clone();
        }
        public int[] heightsCm() { return heights.clone(); }
        public int[] triangles() { return faces.clone(); }
        public byte[] navigation() { return edges.clone(); }
        public String[] tiles() { return tile.clone(); }
    }

    /** Native reader output. A separately exported collision mesh must agree
     * on topology as well as elevation. Snapshot arrays once at the boundary. */
    public static final class Installed
    {
        private final int x,z,pitch,width,height;
        private final int[] visual, renderFaces, collision, collisionFaces;
        private final byte[] links;
        public Installed(int x, int z, int pitch, int width, int height, int[] visual, int[] renderFaces,
                         int[] collision, int[] collisionFaces, byte[] links)
        {
            this.x = x; this.z = z; this.pitch = pitch; this.width = width; this.height = height;
            checkGeo(width > 0 && width <= 64 && height > 0 && height <= 64 &&
                visual != null && visual.length == (width+1)*(height+1) &&
                collision != null && collision.length == visual.length &&
                renderFaces != null && renderFaces.length == width*height*6 &&
                collisionFaces != null && collisionFaces.length == renderFaces.length &&
                links != null && links.length == width*height, "Incomplete terrain products");
            this.visual = visual.clone(); this.renderFaces = renderFaces.clone();
            this.collision = collision.clone(); this.collisionFaces = collisionFaces.clone();
            this.links = links.clone();
        }

        void verify(Grid g, int[] bed, byte[] graph)
        {
            int[] expected = g.triangles();
            checkGeo(x == g.west && z == g.south && pitch == g.pitch && width == g.width && height == g.height &&
                Arrays.equals(bed, visual) && Arrays.equals(bed, collision) &&
                Arrays.equals(expected, renderFaces) && Arrays.equals(expected, collisionFaces) &&
                Arrays.equals(graph, links), "Visual, collision and navigation products must match this patch together");
        }
    }

    public static Surface terrain(String id)
    {
        Entry rule = outpost_extension.require(id, "M476");
        Policy p = new Policy(rule);
        Grid g = new Grid(p);
        byte[] nav = passageChecks(p,g,null);
        p.end();
        return new Surface(p,g,g.bed,nav);
    }

    public static void verifyTerrain(String id, Installed products)
    {
        Entry rule = outpost_extension.require(id, "M476");
        Policy p = new Policy(rule);
        Grid g = new Grid(p);
        byte[] nav = passageChecks(p,g,null);
        p.end();
        checkGeo(products != null, "No installed terrain data");
        products.verify(g,g.bed,nav);
    }

    /** Absolute lowest obstruction over each whole cell, plus reserved or
     * impassable cells. The snapshot includes neighboring parcels and doors. */
    public static final class Clearance
    {
        private final int[] ceiling;
        private final boolean[] excluded;
        public final int yaw;
        public Clearance(int yaw, int[] ceiling, boolean[] excluded)
        {
            checkGeo(ceiling != null && excluded != null && ceiling.length == excluded.length &&
                ceiling.length > 0 && ceiling.length <= 4096 && yaw >= 0 && yaw < 360, "Incomplete clearance survey");
            this.yaw = yaw;
            this.ceiling = ceiling.clone();
            this.excluded = excluded.clone();
        }

        void fit(Grid g, int[] bed, int i, int height)
        {
            int a = g.vertex(i % g.width, i / g.width), c = a + g.width+1;
            int top = Math.max(Math.max(bed[a],bed[a+1]),Math.max(bed[c],bed[c+1]));
            checkGeo(excluded.length == g.cells && !excluded[i] && (long)ceiling[i]-top >= height,
                "The protected width intersects a parcel, obstacle or reserved entrance");
        }
    }

    private static final class Point
    {
        final double x,y,z;
        Point(double x, double y, double z) { this.x = x; this.y = y; this.z = z; }
        Point middle(Point b) { return new Point((x+b.x)*0.5,(y+b.y)*0.5,(z+b.z)*0.5); }
        double distance(Point b) { return StrictMath.hypot(x-b.x,z-b.z); }
        double along(Point b, double px, double pz)
        {
            double dx = b.x-x, dz = b.z-z;
            double d = dx*dx+dz*dz;
            return d == 0 ? 0 : Math.max(0, Math.min(1, ((px-x)*dx+(pz-z)*dz)/d));
        }
        double distanceTo(Point b, double px, double pz)
        {
            double t = along(b,px,pz);
            return StrictMath.hypot(px-x-t*(b.x-x),pz-z-t*(b.z-z));
        }
    }

    private static void flatten(Point a, Point b, Point c, Point d, List<Point> out, int depth)
    {
        // Compare interior controls with a linear cubic's controls in 3D.
        // By convexity the full curve lies within one centimetre of its chord.
        if (linear(a,b,d) && linear(d,c,a))
        {
            checkGeo(out.size() < 513 && a.distance(d) > 0, "Road degenerates or exceeds subdivision budget");
            out.add(d);
            return;
        }
        checkGeo(depth < 12, "Road needs a smaller reviewed patch");
        Point ab=a.middle(b), bc=b.middle(c), cd=c.middle(d);
        Point left=ab.middle(bc), right=bc.middle(cd), m=left.middle(right);
        flatten(a,ab,left,m,out,depth+1);
        flatten(m,right,cd,d,out,depth+1);
    }

    private static boolean linear(Point a, Point b, Point d)
    {
        double x=3*b.x-2*a.x-d.x, y=3*b.y-2*a.y-d.y, z=3*b.z-2*a.z-d.z;
        return x*x+y*y+z*z <= 9;
    }

    private static final class Route
    {
        final Grid g;
        final List<Point> points = new ArrayList<>();
        int radius, headroom, blend, grade = Integer.MAX_VALUE;
        Route(Policy p, boolean road)
        {
            g = new Grid(p);
            Set<String> names = new HashSet<>();
            int count = p.count("travelers",1,32);
            for (int i = 0; i < count; ++i)
            {
                String[] row = p.read("traveler",4);
                checkGeo(names.add(label(row[0])), "A traveler class was repeated");
                radius = Math.max(radius,size(row[1]));
                headroom = Math.max(headroom,size(row[2]));
                grade = Math.min(grade,(int)whole(row[3],0,100000));
            }
            if (road) blend = p.count("blend",1,LIMIT);
            int n = p.count("points",road ? 4 : 2, 64);
            checkGeo(!road || (n-1)%3 == 0, "A road requires joined cubic segments");
            Point[] controls = new Point[n];
            for (int i = 0; i < n; i++)
            {
                String[] r = p.read("point",road ? 3 : 2);
                Point v = new Point(cm(r[0]),road ? cm(r[1]) : 0,cm(r[r.length-1]));
                checkGeo(g.inside(v.x,v.z,(long)radius+blend+(road?1:0)), "Include the entire corridor and both shoulders");
                controls[i] = v;
                if (i == 0 || !road)
                {
                    checkGeo(i == 0 || controls[i-1].distance(v) > 0, "Repeated corridor waypoint");
                    points.add(v);
                }
                else if (i%3 == 0) flatten(controls[i-3],controls[i-2],controls[i-1],v,points,0);
            }
        }

        int gradeAt(int i, int j)
        {
            int x=g.x(i), z=g.z(j), k=g.vertex(i,j);
            double nearest=Double.POSITIVE_INFINITY, center=0;
            for (int n = 1; n < points.size(); ++n)
            {
                Point a=points.get(n-1), b=points.get(n);
                double distance=a.distanceTo(b,x,z);
                if (distance < nearest)
                {
                    nearest = distance;
                    center = a.y + a.along(b,x,z)*(b.y-a.y);
                }
            }
            double t = Math.max(0,Math.min(1,(nearest-radius-1)/blend));
            double smooth = t*t*(3-2*t);
            return (int)Math.round(center+(g.bed[k]-center)*smooth);
        }

        int[] graded()
        {
            int[] result = g.bed.clone();
            for (int j = 0; j <= g.height; j++)
                for (int i = 0; i <= g.width; i++)
                    result[g.vertex(i,j)]=gradeAt(i,j);
            return result;
        }

        boolean touched(int i)
        {
            // A touched square has its centre within the capsule radius plus
            // half its diagonal. Include both sides of every parcel seam.
            double diagonal = StrictMath.sqrt(0.5)*g.pitch;
            double width = radius + diagonal + (blend == 0 ? 0 : 1);
            double x = g.x(i%g.width) + g.pitch*0.5, z = g.z(i/g.width) + g.pitch*0.5;
            for (int n = 1; n < points.size(); ++n)
                if (points.get(n-1).distanceTo(points.get(n),x,z)<=width+blend) return true;
            return false;
        }

        void verify(int[] bed, Clearance[] observed)
        {
            for (int i = 0; i < g.cells; ++i)
            {
                if (!touched(i)) continue;
                checkGeo(g.grade(bed,i,grade), "Slope exceeds a traveler limit across the corridor or shoulder");
                for (Clearance survey : observed)
                    survey.fit(g,bed,i,headroom);
            }
        }
    }

    private static int[] orientations(Policy p)
    {
        int n=p.count("orientations",1,64);
        String[] yaws=p.read("yaw",n);
        int[] values=new int[n];
        int last=-1;
        for (int i=0; i<n; i++)
        {
            last=(int)whole(yaws[i],last+1,359);
            values[i]=last;
        }
        return values;
    }

    public static void protectCorridor(String id, Clearance[] allOrientations)
    {
        Entry rule = outpost_extension.require(id, "M218");
        Policy p = new Policy(rule);
        Route r = new Route(p,false);
        int[] yaws=orientations(p);
        p.end();
        checkGeo(allOrientations != null && allOrientations.length == yaws.length, "Survey every permitted orientation");
        Clearance[] reports = allOrientations.clone();
        for (int i = 0; i < yaws.length; ++i)
            checkGeo(reports[i] != null && reports[i].yaw == yaws[i], "Orientation survey does not match the release");
        r.verify(r.g.bed,reports);
    }

    public static Surface road(String id, Clearance survey)
    {
        Entry rule = outpost_extension.require(id, "M466");
        Policy p = new Policy(rule);
        Route r = new Route(p,true);
        p.end();
        checkGeo(survey != null, "The complete road needs a clearance survey");
        int[] graded = r.graded();
        r.verify(graded,new Clearance[]{survey});
        return new Surface(p,r.g,graded,r.g.navigation(graded,r.grade));
    }

    public static void verifyRoad(String id, Clearance survey, Installed products)
    {
        Entry rule = outpost_extension.require(id, "M466");
        Policy p = new Policy(rule);
        Route r = new Route(p,true);
        p.end();
        checkGeo(survey != null && products != null, "Confirm the built road against its survey");
        int[] graded = r.graded();
        r.verify(graded,new Clearance[]{survey});
        products.verify(r.g,graded,r.g.navigation(graded,r.grade));
    }

    /** Four real server heights, under the patch's diagonal and slope rule.
     * This local reading is deliberately not an Installed or Clearance value. */
    public static final class GroundReading
    {
        public final int xCm,zCm,actualCm,plannedCm,gradeLimit;
        public final boolean measuredGrade,plannedGrade;

        private GroundReading(Grid g, int cell, int limit, String scene, Route road)
        {
            int[] planned=g.bed.clone(), measured=g.bed.clone();
            int worst=-1, sampleX=0, sampleZ=0, sampleActual=0, samplePlan=0;
            for (int i=0; i<4; ++i)
            {
                int column=cell%g.width+(i&1), row=cell/g.width+(i>>1);
                int vertex=g.vertex(column,row), x=g.x(column), z=g.z(row);
                if (road!=null) planned[vertex]=road.gradeAt(column,row);
                measured[vertex]=centimetres(nativeBed(scene,x,z).height);
                int delta=Math.abs(measured[vertex]-planned[vertex]);
                if (delta>worst)
                {
                    sampleX=x; sampleZ=z; sampleActual=measured[vertex]; samplePlan=planned[vertex];
                    worst=delta;
                }
            }
            xCm=sampleX; zCm=sampleZ; actualCm=sampleActual; plannedCm=samplePlan;
            gradeLimit=limit;
            measuredGrade=g.grade(measured,cell,limit);
            plannedGrade=g.grade(planned,cell,limit);
        }
    }

    static outpost_clearance.Bed nativeBed(String scene, int x, int z)
    {
        location spot=new location(x/100f,0f,z/100f,scene);
        checkGeo(centimetres(spot.x)==x && centimetres(spot.z)==z,"Cannot represent this survey point on the native lattice");
        return requireBed(spot);
    }

    private static GroundReading surveyRoute(Entry rule, obj_id station, obj_id player, boolean road)
        throws InterruptedException
    {
        location at=marker(rule,station,player);
        Policy p=new Policy(rule);
        p.local();
        Route route=new Route(p,road);
        if (!road) orientations(p);
        p.end();
        int cell=route.g.markerCell(at);
        checkGeo(route.touched(cell),"Place the marker on the reviewed route or shoulder");
        return new GroundReading(route.g,cell,route.grade,p.scene,road?route:null);
    }

    public static GroundReading surveyCorridor(String id, obj_id station, obj_id player) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M218");
        return surveyRoute(rule,station,player,false);
    }

    public static GroundReading surveyRoad(String id, obj_id station, obj_id player) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M466");
        return surveyRoute(rule,station,player,true);
    }

    public static GroundReading surveyRim(String id, obj_id station, obj_id player) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M476");
        location at=marker(rule,station,player);
        Policy p=new Policy(rule);
        p.local();
        Grid g=new Grid(p);
        int cell=g.markerCell(at);
        int grade=p.count("grade",0,100000);
        checkPassages(p,g,grade,null);
        p.end();
        return new GroundReading(g,cell,grade,p.scene,null);
    }
}
