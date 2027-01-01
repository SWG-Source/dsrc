package script.outpost.world;

import java.util.Locale;
import script.location;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.region;
import script.library.outpost_extension;
import script.library.outpost_geography;
import script.library.outpost_geography_ecology;
import script.library.outpost_geography_planet;
import script.library.outpost_geography_release;
import script.library.outpost_geography_sky;
import script.library.outpost_geography_travel;
import script.library.outpost_geography_travel.Address;
import script.library.outpost_release;
import script.library.outpost_release.Entry;
import script.library.outpost_systems_menu;
import script.library.outpost_world;
import script.library.sui;

/** One explicit signed reading per public station. Never installs transit
 * permissions, records a market opening, accepts a fare or moves a player. */
public class geography_station extends outpost_systems_menu
{
    private static final int MENU=menu_info_types.SERVER_MENU40;
    private static final String KEY="outpost.geography.station";

    private static String action(String feature)
    {
        switch (feature)
        {
            case "M218": return "Check this corridor's grade";
            case "M466": return "Survey the road grade";
            case "M476": return "Compare rim elevations";
            case "M478": return "Survey a potential planting site";
            case "M482": return "Locate the storm front";
            case "M483": return "Find dry ground";
            case "M484": return "Check eclipse conditions";
            case "M485": return "Read market hours";
            case "M495": return "Check the other moon's landing";
            case "M496": return "View my proposed home entrance";
            case "M498": return "Read the lift directory";
            case "M500": return "Locate the return port";
            default: return null;
        }
    }

    private static Entry installed(obj_id self, obj_id player) throws InterruptedException
    {
        if (!isIdValid(self) || !self.isAuthoritative() || self.isBeingDestroyed() || !isObjectPersisted(self)
            || !hasScript(self,"outpost.world.geography_station") || !hasObjVar(self,KEY) || isMob(self)
            || isSpaceScene() || !isInWorldCell(self) || !atConsole(player,self) || !canSee(player,self))
            return null;
        String id=getStringObjVar(self,KEY);
        if (id==null || !outpost_release.has(id,"galaxy.extension/1")) return null;
        try
        {
            String feature=outpost_release.require(id,"galaxy.extension/1").value("feature");
            if (action(feature)==null) return null;
            Entry rule=outpost_extension.require(id,feature);
            outpost_extension.authorize(rule,self);
            Entry base=outpost_extension.binding(rule);
            String family=outpost_extension.family(rule);
            if ("M500".equals(feature) && (!"public".equals(base.value("discovery"))
                || !outpost_world.contains(base.id,self,getStringObjVar(self,"outpost.world.phase"),false)))
                return null;
            if (("galaxy.atmosphere/1".equals(family) || "galaxy.terrain/1".equals(family))
                && !getCurrentSceneName().equals(base.value("world")))
                return null;
            return rule;
        }
        catch (IllegalArgumentException stale) { return null; }
    }

    private static boolean within(obj_id object, String name)
    {
        location at=getLocation(object);
        if (at==null || isIdValid(at.cell)) return false;
        region[] areas=getRegionsAtPoint(at);
        if (areas!=null)
            for (region area : areas)
                if (area!=null && name.equals(area.getName())) return true;
        return false;
    }

    private static String words(String name) { return name.replace('_',' ').replace('-',' '); }
    private static String percent(int points) { return Math.round(points/100f)+"%"; }
    private static String position(double x, double z) { return "("+Math.round(x)+", "+Math.round(z)+")"; }
    private static String point(int xCm, int zCm)
    {
        return String.format(Locale.ROOT,"(%.2f, %.2f)",xCm/100.0,zCm/100.0);
    }

    private static String difference(int delta)
    {
        return delta==0 ? "level with the plan" : Math.abs(delta)+" cm "+(delta>0?"above":"below")+" the plan";
    }

    private static String ground(outpost_geography.GroundReading r, String limit)
    {
        int delta=r.actualCm-r.plannedCm;
        String corners=delta==0 ? "All four corner heights match the plan."
            : "Largest height difference at "+point(r.xCm,r.zCm)+", "+difference(delta)+".";
        String grade=String.format(Locale.ROOT,"%.1f%%",r.gradeLimit/10.0);
        return corners+" At a "+grade+" grade limit, the measured cell is "
            +(r.measuredGrade?"within":"over")+" the limit and the plan is "
            +(r.plannedGrade?"within":"over")+" it. "+limit;
    }
    private static String port(Address stop)
    {
        return words(stop.name)+" on "+words(stop.scene)+" "+position(stop.xCm/100.0,stop.zCm/100.0);
    }

    private static String reading(Entry rule, obj_id self, obj_id player) throws InterruptedException
    {
        switch (rule.value("feature"))
        {
            case "M218":
                return ground(outpost_geography.surveyCorridor(rule.id,self,player),
                    "Door clearance and placement still require a survey.");
            case "M466":
                return ground(outpost_geography.surveyRoad(rule.id,self,player),
                    "This measures one square. Route clearance still needs review.");
            case "M476":
                return ground(outpost_geography.surveyRim(rule.id,self,player),
                    "Collision and path links need separate checks.");
            case "M478":
                outpost_geography_ecology.RootReading tree=outpost_geography_ecology.surveyRoot(rule.id,self,player);
                if (tree==null) return "The planting seed selects no candidate in this square.";
                return "Candidate root at "+point(tree.xCm,tree.zCm)+". Ground is "
                    +difference(tree.actualCm-tree.plannedCm)+". "+(tree.submerged?"This spot is underwater. ":"")
                    +"Spacing, trails and obstructions still determine whether a tree can grow here.";
            case "M482":
                outpost_geography_sky.Front front=outpost_geography_sky.front(rule.id,player,null);
                if (!within(self,front.region) || !within(player,front.region)) return null;
                if (!front.tracked) return "The surveyed front is inactive in this region.";
                return "Storm center "+position(front.centerXCm/100.0,front.centerZCm/100.0)
                    +". Outer radius "+Math.round(front.outerCm/100.0)+" m. Local intensity "
                    +percent(front.visibleIntensity)+".";
            case "M483":
                location shore=outpost_geography_sky.nearestShore(rule.id,self,player);
                return "The nearest clear shore is at "+position(shore.x,shore.z)+".";
            case "M484":
                outpost_geography_sky.Sunlight sky=outpost_geography_sky.eclipse(rule.id);
                if (!within(self,sky.region) || !within(player,sky.region)) return null;
                return "Solar coverage "+percent(sky.coverage)+". Ambient light "+percent(sky.ambient)+".";
            case "M485":
                outpost_geography_sky.Schedule market=outpost_geography_sky.marketSchedule(rule.id,self);
                if (!within(player,market.region)) return null;
                if (market.clockHeld) return "Market hours are suspended during a time correction.";
                return "Current phase is "+words(market.phase)+". The market is scheduled to be "
                    +(market.scheduled?"open.":"closed.");
            case "M495":
                return "The paired landing is "+port(outpost_geography_travel.moonDestination(rule.id,self,player))+".";
            case "M496":
                outpost_geography_release.ProposedDoor door=outpost_geography_release.proposedDoor(rule.id,self,player);
                if (door==null) return null;
                return "Your proposed home entrance is at "+point(door.xCm,door.zCm)
                    +". The housing service must confirm access and ownership before a move. No transfer was requested.";
            case "M498":
                StringBuilder result=new StringBuilder("Direct lift stops");
                for (Address dest : outpost_geography_travel.liftDestinations(rule.id,self,player))
                    result.append("\n").append(words(dest.layer)).append(" / ").append(port(dest));
                return result.toString();
            case "M500":
                return "The independent return port is "+port(outpost_geography_planet.fallback(rule.id))+".";
            default:
                return null;
        }
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        Entry rule=installed(self,player);
        if (rule!=null && "M496".equals(rule.value("feature")))
        {
            // Only the signed owner of the original live home sees the entry.
            // Resolve the owner again when handling the actual menu selection.
            try { if (outpost_geography_release.proposedDoor(rule.id,self,player)==null) rule=null; }
            catch (IllegalArgumentException unavailable) { rule=null; }
        }
        offerMenu(rule,self,player,menu,MENU,rule==null?"":action(rule.value("feature")));
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item!=MENU) return SCRIPT_CONTINUE;
        Entry rule=installed(self,player);
        if (!chose(rule,self,player,item)) return SCRIPT_CONTINUE;
        String answer=null;
        try { answer=reading(rule,self,player); }
        catch (IllegalArgumentException unavailable) { /* No stale or cross-region information. */ }
        if (answer==null)
        {
            String feature=rule.value("feature");
            if ("M496".equals(feature))
                tell(player,"The original home and doorway could not be confirmed. Check with the housing service.");
            else if ("M218".equals(feature) || "M466".equals(feature) || "M476".equals(feature) || "M478".equals(feature))
                tell(player,"The survey is unavailable. Check the marker against the approved terrain patch.");
            else tell(player,"This station cannot confirm current conditions. Check the local route before travel.");
        }
        else if (answer.indexOf('\n')>=0 || answer.length()>240) sui.msgbox(self,player,answer);
        else tell(player,answer);
        return SCRIPT_CONTINUE;
    }
}
