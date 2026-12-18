package script.faction_perk.hq;

import script.dictionary;
import script.library.factions;
import script.library.gcw;
import script.library.hq;
import script.location;
import script.string_id;
import script.obj_id;

public class objective_manager extends script.base_script
{
    public objective_manager()
    {
    }
    private static final int VULN_DELAY = 14400;
    public int OnAttach(obj_id self) throws InterruptedException
    {
        if (!hasObjVar(self, "isPvpBase"))
        {
            messageTo(self, "handlePveVulnerability", null, VULN_DELAY, true);
            return SCRIPT_CONTINUE;
        }
        messageTo(self, "handleLoadVulnerability", null, VULN_DELAY, true);
        return SCRIPT_CONTINUE;
    }
    public int OnInitialize(obj_id self) throws InterruptedException
    {
        if (!hasObjVar(self, "isPvpBase"))
        {
            messageTo(self, "handlePveVulnerability", null, VULN_DELAY, true);
            return SCRIPT_CONTINUE;
        }
        messageTo(self, "handleLoadVulnerability", null, VULN_DELAY, true);
        return SCRIPT_CONTINUE;
    }
    public int OnDetach(obj_id self) throws InterruptedException
    {
        boolean wasVulnerable = hasObjVar(self, hq.VAR_OBJECTIVE_ID);
        hq.unloadVulnerability(self);
        announceVulnerabilityChange(self, wasVulnerable);
        return SCRIPT_CONTINUE;
    }
    public int handlePveVulnerability(obj_id self, dictionary params) throws InterruptedException
    {
        hq.loadFullTimeVulnerability(self);
        return SCRIPT_CONTINUE;
    }
    public int handleLoadVulnerability(obj_id self, dictionary params) throws InterruptedException
    {
        boolean wasVulnerable = hasObjVar(self, hq.VAR_OBJECTIVE_ID);
        hq.loadVulnerability(self);
        announceVulnerabilityChange(self, wasVulnerable);
        return SCRIPT_CONTINUE;
    }
    public int handleUnloadVulnerability(obj_id self, dictionary params) throws InterruptedException
    {
        boolean wasVulnerable = hasObjVar(self, hq.VAR_OBJECTIVE_ID);
        hq.unloadVulnerability(self);
        announceVulnerabilityChange(self, wasVulnerable);
        return SCRIPT_CONTINUE;
    }
    private void announceVulnerabilityChange(obj_id self, boolean wasVulnerable) throws InterruptedException
    {
        // A reload can tear down and rebuild the objectives. Only compare the final states.
        boolean vulnerable = hasObjVar(self, hq.VAR_OBJECTIVE_ID);
        if (vulnerable == wasVulnerable || !hasObjVar(self, "isPvpBase"))
        {
            return;
        }
        String region = gcw.getGcwRegion(self);
        if (region == null || region.isEmpty())
        {
            return;
        }
        location loc = getLocation(self);
        String message = factions.getFaction(self) + " " + localize(getNameStringId(self))
                + " in GCW region " + localize(new string_id("gcw_regions", region))
                + " at " + localize(new string_id("planet_n", loc.area)) + " (" + (int)loc.x + ", " + (int)loc.z + ")"
                + (vulnerable ? " is now vulnerable." : " is no longer vulnerable.");
        // The GCW channel is client-side. Route this galaxy broadcast only to that channel.
        chatSendToRoom(getGameChatCode() + "." + getGalaxyName() + ".system", "[GCW BASE] " + message, null);
    }
    public int handleFlagVulnerabilityChange(obj_id self, dictionary params) throws InterruptedException
    {
        int status = params.getInt("status");
        LOG("hq", "faction_perk.hq.objective_manager -- handleFlagVulnerability: message received. Firing hq.planetMapVulnerabilityStatusChange(self, status) immediately with status of: " + status);
        hq.planetMapVulnerabilityStatusChange(self, status);
        return SCRIPT_CONTINUE;
    }
}
