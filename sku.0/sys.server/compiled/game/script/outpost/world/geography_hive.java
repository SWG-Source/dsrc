package script.outpost.world;

import script.dictionary;
import script.obj_id;
import script.library.instance;
import script.library.outpost_extension;
import script.library.outpost_geography_rooms;
import script.library.outpost_geography_rooms.Expedition;
import script.library.outpost_release.Entry;
import script.library.utils;

/** Companion on one enrolled instance manager. Native spawning, admission,
 * evacuation and lockouts retain their own authority. A loader must still
 * verify its installed templates and portal links before using this layout. */
public class geography_hive extends script.base_script
{
    private static final String KEY="outpost.geography.hive";
    private static final String WATCH="outpost.geography.hiveWatch";
    private static final String CLOSING="outpost.geography.hiveClosing";

    private static Entry installed(obj_id self) throws InterruptedException
    {
        if (!isIdValid(self) || !self.isAuthoritative() || self.isBeingDestroyed()
            || !hasScript(self,"outpost.world.geography_hive") || !hasScript(self,"systems.instance.instance_manager")
            || !hasObjVar(self,KEY)) return null;
        String id=getStringObjVar(self,KEY);
        if (id==null || id.isEmpty()) return null;
        Entry e=outpost_extension.require(id,"M465");
        outpost_extension.authorize(e,self);
        if (!isObjectPersisted(self) || !outpost_extension.binding(e).value("zone").equals(instance.getInstanceName(self)))
            throw new IllegalArgumentException("Use the designated persistent native instance manager");
        return e;
    }

    private static void remember(obj_id self, Expedition selected) throws InterruptedException
    {
        if (!utils.setScriptVar(self,WATCH,selected.receipt)
            || !selected.receipt.equals(utils.getStringScriptVar(self,WATCH)))
            throw new IllegalArgumentException("Cannot retain the native run receipt");
    }

    private static void hold(String action)
    {
        CustomerServiceLog("outpost-geography","Hive "+action+" held. Verify the original manager, party, occupied area and pinned layout.");
    }

    // The manager writes its identity, roster and clock before sending
    // beginSpawn. Never use a dictionary as evidence without those reads.
    public int beginSpawn(obj_id self, dictionary data) throws InterruptedException
    {
        try
        {
            Entry e=installed(self);
            if (e==null || data==null || !self.equals(data.getObjId("instance_id"))
                || !instance.getInstanceName(self).equals(data.getString("instance_name"))
                || !isIdValid(instance.getInstanceOwner(self))
                || !instance.getInstanceOwner(self).equals(data.getObjId("owner"))
                || !instance.getInstanceOwner(self).equals(data.getObjId("player"))
                || data.getInt("start_time")!=instance.getInstanceStartTime(self)
                || data.getInt("team")!=1 || instance.getInstanceTeam(self)!=1)
                return SCRIPT_CONTINUE;
            utils.removeScriptVar(self,CLOSING);
            utils.removeScriptVar(self,WATCH);
            remember(self,outpost_geography_rooms.expedition(e.id,self));
        }
        catch (IllegalArgumentException unavailable) { hold("selection"); }
        return SCRIPT_CONTINUE;
    }

    private static int recover(obj_id self) throws InterruptedException
    {
        try
        {
            Entry e=installed(self);
            if (e!=null && instance.getInstanceStartTime(self)>=0)
                remember(self,outpost_geography_rooms.resumeExpedition(e.id,self));
        }
        catch (IllegalArgumentException unavailable) { hold("recovery"); }
        return SCRIPT_CONTINUE;
    }

    public int OnAttach(obj_id self) throws InterruptedException { return recover(self); }
    public int OnInitialize(obj_id self) throws InterruptedException { return recover(self); }

    public int OnDetach(obj_id self) throws InterruptedException
    {
        // Do not erase durable room choices when an observer is removed.
        utils.removeScriptVar(self,CLOSING);
        utils.removeScriptVar(self,WATCH);
        return SCRIPT_CONTINUE;
    }

    private static boolean finish(Entry e, obj_id self, String receipt) throws InterruptedException
    {
        if (!outpost_geography_rooms.retireExpedition(e.id,self,receipt)) return false;
        utils.removeScriptVar(self,CLOSING);
        utils.removeScriptVar(self,WATCH);
        return true;
    }

    public int cleanupSpawn(obj_id self, dictionary data) throws InterruptedException
    {
        try
        {
            Entry e=installed(self);
            if (e==null || !utils.hasScriptVar(self,WATCH) || !self.equals(instance.getInstanceOwner(self))
                || instance.getInstanceStartTime(self)!=-1 || instance.getInstanceTeam(self)!=-1)
                return SCRIPT_CONTINUE;
            String receipt=utils.getStringScriptVar(self,WATCH);
            if (receipt==null) return SCRIPT_CONTINUE;
            if (!finish(e,self,receipt) && !utils.hasScriptVar(self,CLOSING))
            {
                // requestExitPlayer is asynchronous. Allow a single deferred
                // observation. If the buildout is still occupied, retain it.
                dictionary pending=new dictionary();
                pending.put("receipt",receipt);
                pending.put("pin",e.fingerprint);
                if (!utils.setScriptVar(self,CLOSING,receipt)
                    || !messageTo(self,"outpostGeographyRetire",pending,1.0f,false))
                {
                    utils.removeScriptVar(self,CLOSING);
                    hold("retirement");
                }
            }
        }
        catch (IllegalArgumentException unavailable) { hold("retirement"); }
        return SCRIPT_CONTINUE;
    }

    public int outpostGeographyRetire(obj_id self, dictionary data) throws InterruptedException
    {
        try
        {
            Entry e=installed(self);
            if (e==null || data==null || !e.fingerprint.equals(data.getString("pin"))
                || !utils.hasScriptVar(self,CLOSING) || !utils.hasScriptVar(self,WATCH))
                return SCRIPT_CONTINUE;
            String receipt=data.getString("receipt");
            if (receipt==null || !receipt.equals(utils.getStringScriptVar(self,CLOSING))
                || !receipt.equals(utils.getStringScriptVar(self,WATCH)))
                return SCRIPT_CONTINUE;
            utils.removeScriptVar(self,CLOSING);
            if (!finish(e,self,receipt)) hold("retirement");
        }
        catch (IllegalArgumentException unavailable) { hold("retirement"); }
        return SCRIPT_CONTINUE;
    }
}
