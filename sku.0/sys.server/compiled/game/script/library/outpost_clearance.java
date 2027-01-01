package script.library;

import script.location;
import script.obj_id;

/** Exact, read-only queries against the active game scene. The stock
 * isValidLocation(location, radius) entry returns true unconditionally in
 * this revision. Only the optional Outpost bridge can establish clearance. */
final class outpost_clearance extends script.base_script
{
    private outpost_clearance() {}

    private static boolean inScene(location point)
    {
        return point != null && point.area != null && point.area.equals(getCurrentSceneName())
            && Float.isFinite(point.x) && Float.isFinite(point.y) && Float.isFinite(point.z);
    }

    // A missing or unloaded tile is different from a valid sea-level surface.
    static float terrain(float x, float z)
    {
        if (!Float.isFinite(x) || !Float.isFinite(z)) return Float.NaN;
        try { return outpostTerrainHeight(x, z); }
        catch (UnsatisfiedLinkError unavailable) { return Float.NaN; }
    }

    /** Paired read of the loaded procedural bed and optional water table.
     * Compare raw heights before rounding for display or policy checks. */
    static final class Bed
    {
        final float height, surface;
        final boolean water, submerged;

        private Bed(float[] point)
        {
            height=point[0];
            water=point.length==2;
            surface=water ? point[1] : Float.NaN;
            submerged=water && height<surface;
        }

        boolean dryAt(float y)
        {
            return Float.isFinite(y) && !submerged && (!water || y>=surface);
        }
    }

    // A positive margin also requires the native baked water rectangle
    // to be available and clear. Absence, overspill or an old bridge holds.
    static Bed bed(location point, float dryMargin)
    {
        if (!inScene(point) || !isIdNull(point.cell) || isSpaceScene()
            || !Float.isFinite(dryMargin) || dryMargin<0f) return null;
        float[] sample;
        try { sample=outpostTerrainPoint(point.x,point.z,dryMargin); }
        catch (UnsatisfiedLinkError unavailable) { return null; }
        if (sample==null || (sample.length!=1 && sample.length!=2)
            || !Float.isFinite(sample[0]) || (sample.length==2 && !Float.isFinite(sample[1]))) return null;
        return new Bed(sample);
    }

    static float ground(obj_id actor, location point, float tolerance)
    {
        if (!isIdValid(actor) || !inScene(point) || !Float.isFinite(tolerance) || tolerance < 0f) return Float.NaN;
        try { return outpostGroundHeight(actor.getValue(), point, tolerance); }
        catch (UnsatisfiedLinkError unavailable) { return Float.NaN; }
    }

    static boolean sphere(location center, float radius)
    {
        if (!inScene(center) || !Float.isFinite(radius) || radius <= 0f) return false;
        try { return outpostClearAt(center, radius); }
        catch (UnsatisfiedLinkError unavailable) { return false; }
    }

    // Standing and dismount destinations are measured at the feet. Keep the
    // envelope tangent to the supporting floor and in the same cell.
    static boolean standing(location point, float radius)
    {
        if (!inScene(point)) return false;
        location center = new location(point);
        center.y += radius;
        return sphere(center, radius);
    }
}
