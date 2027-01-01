package script.outpost.world;

import script.dictionary;
import script.obj_id;
import script.library.outpost_extension;
import script.library.outpost_geography_rooms;
import script.library.outpost_geography_rooms.VaultRisk;
import script.library.outpost_release.Entry;

/** Attach only to a reviewed vault and the native cells enrolled to warn
 * arriving players. Admission and recovery stay with the building service. */
public class geography_vault extends script.base_script
{
    private static final String KEY="outpost.geography.vault";

    private static Entry installed(obj_id host) throws InterruptedException
    {
        if (!isIdValid(host) || host.isBeingDestroyed() || !host.isAuthoritative()
            || !hasObjVar(host,KEY) || !hasScript(host,"outpost.world.geography_vault")) return null;
        String id=getStringObjVar(host,KEY);
        if (id==null || id.isEmpty()) return null;
        Entry e=outpost_extension.require(id,"M463");
        outpost_extension.authorize(e,host);
        return e;
    }

    private static void unavailable()
    {
        CustomerServiceLog("outpost-geography","Vault warning unavailable. Recheck the pinned cells and original flood record.");
    }

    public int OnReceivedItem(obj_id self, obj_id source, obj_id transferer, obj_id item)
        throws InterruptedException
    {
        if (!isIdValid(item) || !isPlayer(item) || !isPlayerConnected(item)) return SCRIPT_CONTINUE;
        try
        {
            Entry e=installed(self);
            if (e==null || getCellName(self)==null) return SCRIPT_CONTINUE;
            obj_id building=getTopMostContainer(self);
            if (!isIdValid(building) || self.equals(building) || !hasScript(building,"outpost.world.geography_vault")
                || !e.id.equals(getStringObjVar(building,KEY))) return SCRIPT_CONTINUE;
            dictionary data=new dictionary();
            data.put("player",item);
            data.put("cell",self);
            data.put("pin",e.fingerprint);
            if (!messageTo(building,"outpostGeographyVaultArrival",data,0.0f,false)) unavailable();
        }
        catch (IllegalArgumentException stale) { unavailable(); }
        return SCRIPT_CONTINUE;
    }

    public int outpostGeographyVaultArrival(obj_id self, dictionary data) throws InterruptedException
    {
        if (data==null) return SCRIPT_CONTINUE;
        try
        {
            Entry e=installed(self);
            if (e==null || !e.fingerprint.equals(data.getString("pin"))) return SCRIPT_CONTINUE;
            obj_id player=data.getObjId("player"), cell=data.getObjId("cell");
            if (!isIdValid(player) || !isPlayer(player) || !isPlayerConnected(player)
                || !isIdValid(cell) || !self.equals(getTopMostContainer(cell))) return SCRIPT_CONTINUE;
            VaultRisk risk=outpost_geography_rooms.vaultArrival(e.id,self,cell,player);
            if (risk==VaultRisk.CHANGING)
                sendSystemMessage(player,"A water level change is pending in this chamber. Use the marked evacuation route.",null);
            else if (risk==VaultRisk.CLOSED)
                sendSystemMessage(player,"The vault record marks this chamber as closed. Use the marked evacuation route.",null);
        }
        catch (IllegalArgumentException stale) { unavailable(); }
        return SCRIPT_CONTINUE;
    }
}
