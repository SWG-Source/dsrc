package script.library;

import java.util.ArrayList;
import java.util.UUID;
import script.dictionary;
import script.menu_info;
import script.menu_info_data;
import script.menu_info_types;
import script.obj_id;
import script.string_id;
import script.library.outpost_personal_contacts.SensorContact;
import script.library.outpost_release.Entry;

/** M434. Only the recipient's authority opens and reads the native pair.
 * A deferred message names a transient server ticket, never a target or
 * observation. Recheck the matching invitation on its original owner. */
public abstract class outpost_personal_wing extends outpost_personal
{
    protected static final int WING = menu_info_types.SERVER_MENU24;
    private static final String SCRIPT = "outpost.personal.wingman";
    private static final String SELECTOR = "outpost.personalWingman";
    private static final String PROCESS = UUID.randomUUID().toString();
    private static final String MENU = "outpost.wingReview.menu";
    private static final String PICK = "outpost.wingReview.pick";
    private static final String SENT = "outpost.wingReview.sent";
    private static final String IN = "outpost.wingReview.offer";

    private static dictionary stored(obj_id actor, String path) throws InterruptedException
    {
        return utils.hasScriptVar(actor,path) ? utils.getDictionaryScriptVar(actor,path) : null;
    }

    private static boolean local(dictionary row)
    {
        return row!=null && PROCESS.equals(row.getString("process"));
    }

    private static boolean matches(dictionary row, dictionary event)
    {
        return local(row) && event!=null && event.isString("session") &&
            row.getString("session").equals(event.getString("session"));
    }

    private static dictionary signal(dictionary row)
    {
        dictionary event=new dictionary();
        event.put("session",row.getString("session"));
        event.put("leader",row.getObjId("leader"));
        return event;
    }

    private static boolean currentPage(obj_id self, dictionary row, dictionary response)
    {
        return local(row) && response!=null && response.isObjId("player") && sameId(self,response.getObjId("player"))
            && response.isInt("pageId") && row.getInt("page")==response.getInt("pageId");
    }

    private static boolean enrolled(Entry rule, obj_id actor) throws InterruptedException
    {
        String ref="outpost.extensions."+rule.value("scope");
        return liveObject(actor) && hasScript(actor,SCRIPT) && hasObjVar(actor,SELECTOR) &&
            rule.id.equals(getStringObjVar(actor,SELECTOR)) &&
            hasObjVar(actor,ref+".entry") && rule.id.equals(getStringObjVar(actor,ref+".entry")) &&
            hasObjVar(actor,ref+".pin") && rule.fingerprint.equals(getStringObjVar(actor,ref+".pin"));
    }

    private static Terms terms(obj_id self, dictionary prior) throws InterruptedException
    {
        ensure(isSpaceScene() && hasObjVar(self,SELECTOR),"Enter space with the approved wing entry.");
        Entry rule=outpost_extension.require(getStringObjVar(self,SELECTOR),"M434");
        Terms t=personal(rule,self);
        ensure(enrolled(rule,self) && (prior==null || local(prior) && rule.id.equals(prior.getString("entry")) &&
            rule.fingerprint.equals(prior.getString("pin"))),"Wing contact enrollment changed.");
        return t;
    }

    private static int remaining(dictionary row, int seconds)
    {
        long age=(long)getGameTime()-row.getInt("start");
        return local(row) && age>=0 && age<seconds ? seconds-(int)age : 0;
    }

    private static String name(obj_id pilot)
    {
        String raw=getPlayerName(pilot);
        String label=raw==null ? "" : raw.replaceAll("[^a-zA-Z0-9 '-]","").trim();
        return label.isEmpty()?"Pilot #"+oid(pilot):label;
    }

    private static String contact(obj_id ship)
    {
        String chassis=getShipChassisType(ship);
        return (chassis==null ? "ship" : chassis.replaceAll("[^a-zA-Z0-9 _-]",""))+" #"+oid(ship);
    }

    private static obj_id focus(obj_id leader, obj_id hull, Terms t) throws InterruptedException
    {
        obj_id target=getLookAtTarget(hull);
        ensure(isIdValid(getGroupObject(leader)) && liveObject(target) && !sameId(target,hull) &&
            space_utils.isShip(target) && isInWorld(target) && getShipCurrentChassisHitPoints(target)>0 &&
            separation(getWorldLocation(hull),getWorldLocation(target))<=t.number("rangeMeters") &&
            canSee(hull,target) && pvpCanAttack(hull,target),"Choose a live hostile ship in range.");
        return target;
    }

    // This is only a chooser filter. Both observations must still be made by
    // OutpostFlightFeed at delivery, during refresh and on explicit acceptance.
    private static obj_id candidate(Terms t, dictionary d, obj_id peer) throws InterruptedException
    {
        ensure(enrolled(t.rule,peer) && !sameId(peer,d.getObjId("leader")) &&
            sameId(getGroupObject(peer),d.getObjId("group")),"Choose an enrolled group member.");
        obj_id hull=outpost_personal_contacts.pilotShip(peer), target=d.getObjId("target");
        Entry binding=outpost_extension.binding(t.rule);
        ensure(!sameId(hull,target) && !sameId(hull,d.getObjId("leadHull")) &&
            binding.value("shipTemplate").equals(getTemplateName(hull)) &&
            binding.value("chassisKey").equals(getShipChassisType(hull)) &&
            separation(getWorldLocation(hull),getWorldLocation(target))<=t.number("rangeMeters") &&
            canSee(hull,target) && pvpCanAttack(hull,target),"The receiving ship is ineligible.");
        return hull;
    }

    private static Terms review(obj_id leader, dictionary d) throws InterruptedException
    {
        Terms t=terms(leader,d);
        obj_id hull=outpost_personal_contacts.pilotShip(leader);
        ensure(remaining(d,30)>0 && sameId(leader,d.getObjId("leader")) && sameId(hull,d.getObjId("leadHull")) &&
            sameId(getGroupObject(leader),d.getObjId("group")) && sameId(focus(leader,hull,t),d.getObjId("target")) &&
            stored(leader,SENT)==null,"Reopen the menu with your current flight.");
        return t;
    }

    protected static void wingMenu(obj_id self, menu_info menu) throws InterruptedException
    {
        utils.removeScriptVar(self,MENU);
        if (menu==null || menu.getMenuItemByType(WING)!=null || !isSpaceScene()) return;
        Terms t=terms(self,null);
        dictionary sent=stored(self,SENT);
        if (sent!=null && remaining(sent,t.number("offerSec"))==0)
        {
            utils.removeScriptVar(self,SENT);
            sent=null;
        }
        dictionary d=new dictionary();
        d.put("process",PROCESS);
        d.put("entry",t.rule.id);
        d.put("pin",t.rule.fingerprint);
        d.put("leader",self);
        d.put("start",getGameTime());
        if (sent!=null) d.put("withdraw",sent.getString("session"));
        else
        {
            obj_id hull=outpost_personal_contacts.pilotShip(self);
            d.put("leadHull",hull);
            d.put("target",focus(self,hull,t));
            d.put("group",getGroupObject(self));
        }
        int index=menu.addRootMenu(WING,new string_id(sent==null?"Share wing contact":"Withdraw wing contact"));
        menu_info_data item=index>0 ? menu.getMenuItemById(index) : null;
        if (item!=null && utils.setScriptVar(self,MENU,d)) item.setServerNotify(true);
    }

    private static void closePicker(obj_id self, dictionary row) throws InterruptedException
    {
        utils.removeScriptVar(self,PICK);
        if (local(row)) forceCloseSUIPage(row.getInt("page"));
    }

    protected static void wingSelect(obj_id self) throws InterruptedException
    {
        dictionary d=stored(self,MENU);
        sendDirtyObjectMenuNotification(self);
        if (!local(d)) return;
        utils.removeScriptVar(self,MENU);
        if (d.isString("withdraw"))
        {
            dictionary sent=stored(self,SENT);
            if (local(sent) && d.getString("withdraw").equals(sent.getString("session")))
            {
                utils.removeScriptVar(self,SENT);
                sendSystemMessage(self,"Wing contact withdrawn.",null);
            }
            return;
        }
        Terms t=review(self,d);
        closePicker(self,stored(self,PICK));
        ArrayList<obj_id> pilots=new ArrayList<>(), hulls=new ArrayList<>();
        ArrayList<String> choices=new ArrayList<>();
        obj_id[] members=getGroupMemberIds(d.getObjId("group"));
        if (members!=null) for (obj_id peer : members)
        {
            if (!isIdValid(peer) || sameId(peer,self) || pilots.contains(peer)) continue;
            obj_id hull;
            try { hull=candidate(t,d,peer); }
            catch (IllegalArgumentException unavailable) { continue; }
            choices.add(name(peer)+"  ("+contact(hull)+")");
            pilots.add(peer);
            hulls.add(hull);
        }
        if (pilots.isEmpty() || pilots.size()>sui.MAX_ARRAY_SIZE)
        {
            sendSystemMessage(self,"No eligible wingmate. Check the enrolled ship, group, range and combat permissions.",null);
            return;
        }
        d.put("pilots",pilots.toArray(new obj_id[0]));
        d.put("hulls",hulls.toArray(new obj_id[0]));
        d.put("session",UUID.randomUUID().toString());
        d.put("start",getGameTime());
        int page=sui.listbox(self,self,"Offer "+contact(d.getObjId("target"))+
            " to one pilot. Keep your current target until they respond.",sui.OK_CANCEL,"Share wing contact",
            choices.toArray(new String[0]),"outpostWingChoose");
        ensure(page>=0,"Cannot offer the contact.");
        d.put("page",page);
        if (!utils.setScriptVar(self,PICK,d) || !messageTo(self,"outpostWingTimeout",signal(d),30f,false))
        {
            closePicker(self,d);
            throw new IllegalArgumentException("Cannot retain this pilot list.");
        }
    }

    protected static void wingChoose(obj_id self, dictionary params) throws InterruptedException
    {
        dictionary d=stored(self,PICK);
        if (!currentPage(self,d,params)) return;
        utils.removeScriptVar(self,PICK);
        if (sui.getIntButtonPressed(params)!=sui.BP_OK) return;
        Terms t=review(self,d);
        String selected=params.getString(sui.LISTBOX_LIST+"."+sui.PROP_SELECTEDROW);
        ensure(selected!=null && selected.matches("[0-9]{1,2}"),"Choose a pilot.");
        int i=Integer.parseInt(selected);
        obj_id[] pilots=d.getObjIdArray("pilots"), hulls=d.getObjIdArray("hulls");
        ensure(i<pilots.length && i<hulls.length && sameId(candidate(t,d,pilots[i]),hulls[i]),"Choose the current ship.");
        d.remove("pilots");
        d.remove("hulls");
        d.remove("page");
        d.put("pilot",pilots[i]);
        d.put("hull",hulls[i]);
        d.put("start",getGameTime());
        // A fresh ticket prevents the chooser's delayed timeout from matching the invitation.
        d.put("session",UUID.randomUUID().toString());
        int seconds=t.number("offerSec");
        ensure(utils.setScriptVar(self,SENT,d),"Cannot record this invitation.");
        sendDirtyObjectMenuNotification(self);
        if (!messageTo(self,"outpostWingTimeout",signal(d),seconds,false) ||
            !messageTo(pilots[i],"outpostWingInvite",signal(d),0f,false))
        {
            utils.removeScriptVar(self,SENT);
            throw new IllegalArgumentException("The other pilot is unavailable.");
        }
        sendSystemMessage(self,"Contact offered to "+name(pilots[i])+". Keep tracking for up to "+seconds+" seconds.",null);
    }

    protected static void wingTimeout(obj_id self, dictionary event) throws InterruptedException
    {
        dictionary picker=stored(self,PICK);
        if (matches(picker,event)) closePicker(self,picker);
        if (matches(stored(self,SENT),event))
        {
            utils.removeScriptVar(self,SENT);
            sendDirtyObjectMenuNotification(self);
        }
        dictionary offer=stored(self,IN);
        if (matches(offer,event)) end(self,offer,true,false);
    }

    private static long[] nativePair(obj_id self, dictionary offer, int mode, int seconds, int range)
    {
        try
        {
            return outpostWingPair(self.getValue(),offer.getObjId("leader").getValue(),
                offer.getObjId("target").getValue(),offer.getLong("token"),mode,seconds,range);
        }
        catch (UnsatisfiedLinkError unavailable)
        {
            throw new IllegalArgumentException("The wing feed is unavailable.");
        }
    }

    // Each mode 2 call must return a later observation on BOTH sources.
    // The contacts service compares both generations, samples and deadline.
    private static obj_id observe(obj_id self, dictionary offer, boolean opening, boolean accept) throws InterruptedException
    {
        obj_id lead=offer.getObjId("leader"), target=offer.getObjId("target");
        Terms t=terms(self,offer);
        ensure(enrolled(t.rule,lead),"The other pilot left.");
        dictionary sent=stored(lead,SENT);
        ensure(matches(sent,offer) && sameId(lead,sent.getObjId("leader")) && sameId(self,sent.getObjId("pilot")) &&
            t.rule.id.equals(sent.getString("entry")) && t.rule.fingerprint.equals(sent.getString("pin")) &&
            sameId(target,sent.getObjId("target")) && sameId(getGroupObject(self),sent.getObjId("group")) &&
            sameId(getGroupObject(lead),sent.getObjId("group")),"This invitation was withdrawn.");
        int remaining=remaining(sent,t.number("offerSec"));
        ensure(remaining>0,"The invitation expired.");
        ensure(offer.isLong("token") && offer.isLong("serial") &&
            (opening ? !accept && offer.getLong("token")==0 && offer.getLong("serial")==0 :
                offer.getLong("token")>0 && offer.getLong("serial")>0),"Choose the current contact.");
        long[] r=nativePair(self,offer,opening?1:2,remaining,t.number("rangeMeters"));
        ensure(r!=null && r.length==11 && r[0]>0,"Both pilots must still detect the contact.");
        if (opening)
        {
            offer.put("token",r[0]);
            offer.put("opened",r[10]);
            offer.put("start",sent.getInt("start"));
            offer.put("seconds",t.number("offerSec"));
        }
        ensure(r[0]==offer.getLong("token") && r[1]==getGameTime() && r[2]==sent.getObjId("hull").getValue() &&
            r[6]==sent.getObjId("leadHull").getValue() && r[10]==offer.getLong("opened") &&
            r[10]>=sent.getInt("start") && r[10]<=r[1] && (!opening || r[10]==r[1]),"The flight changed.");
        SensorContact own=new SensorContact(self,sent.getObjId("hull"),target,r[3],r[4],r[5],(int)r[1],true);
        SensorContact other=new SensorContact(lead,sent.getObjId("leadHull"),target,r[7],r[8],r[9],(int)r[1],true);
        if (opening)
            offer.put("serial",outpost_personal_contacts.handoff(t.rule.id,self,lead,target,own,other));
        else if (accept)
            return outpost_personal_contacts.takeHandoff(t.rule.id,self,offer.getLong("serial"),lead,target,own,other);
        else
            outpost_personal_contacts.refreshHandoff(t.rule.id,self,offer.getLong("serial"),lead,target,own,other);
        return null;
    }

    // Match the transient session before removing UI state. The old native
    // token and Java serial can each revoke only their own subscription.
    private static void end(obj_id self, dictionary offer, boolean close, boolean taken) throws InterruptedException
    {
        if (!local(offer)) return;
        dictionary active=stored(self,IN);
        if (matches(active,offer)) utils.removeScriptVar(self,IN);
        if (offer.getLong("token")>0)
        {
            try { nativePair(self,offer,0,0,0); }
            catch (IllegalArgumentException unavailable) { /* The native lease also expires. */ }
        }
        if (close && offer.isInt("page") && (active==null || matches(active,offer)))
            forceCloseSUIPage(offer.getInt("page"));
        if (!taken && offer.getLong("serial")>0)
        {
            try { outpost_personal_contacts.cancelHandoff(offer.getString("entry"),self,offer.getLong("serial")); }
            catch (IllegalArgumentException retired) { /* A retired pin cannot consume a contact. */ }
        }
        dictionary done=signal(offer);
        done.put("pilot",self);
        done.put("taken",taken);
        messageTo(offer.getObjId("leader"),"outpostWingClosed",done,0f,false);
    }

    protected static void wingClosed(obj_id self, dictionary event) throws InterruptedException
    {
        dictionary sent=stored(self,SENT);
        if (!matches(sent,event) || !sameId(event.getObjId("pilot"),sent.getObjId("pilot"))) return;
        utils.removeScriptVar(self,SENT);
        sendDirtyObjectMenuNotification(self);
        sendSystemMessage(self,event.getBoolean("taken")?"Wingmate accepted the contact.":"Wing contact closed.",null);
    }

    private static void schedule(obj_id self, dictionary offer) throws InterruptedException
    {
        dictionary next=signal(offer);
        int step=offer.getInt("step")+1;
        offer.put("step",step);
        next.put("step",step);
        ensure(utils.setScriptVar(self,IN,offer) && messageTo(self,"outpostWingPulse",next,0.5f,false),
            "Cannot follow the wing contact.");
    }

    protected static void wingInvite(obj_id self, dictionary event) throws InterruptedException
    {
        if (event==null || !event.isObjId("leader")) return;
        obj_id lead=event.getObjId("leader");
        if (!liveObject(lead) || sameId(self,lead)) return;
        dictionary sent=stored(lead,SENT);
        if (!matches(sent,event) || !sameId(self,sent.getObjId("pilot"))) return;
        dictionary active=stored(self,IN);
        if (matches(active,event)) return;
        if (active!=null && remaining(active,active.getInt("seconds"))==0)
        {
            // A delayed or lost pulse must not permanently block the next invitation.
            utils.removeScriptVar(self,IN);
            end(self,active,true,false);
            active=null;
        }
        dictionary offer=signal(sent);
        offer.put("process",PROCESS);
        offer.put("entry",sent.getString("entry"));
        offer.put("pin",sent.getString("pin"));
        offer.put("target",sent.getObjId("target"));
        offer.put("token",0L);
        offer.put("serial",0L);
        offer.put("step",0);
        boolean armed=false;
        try
        {
            // Never let a second requester replace a pilot's open confirmation.
            if (active!=null) return;
            observe(self,offer,true,false);
            int page=sui.msgbox(self,self,name(lead)+" offers a contact. Identify the ship in a message? "+
                "Your target and weapons will stay unchanged.",sui.YES_NO,"Wing contact","outpostWingAccept");
            ensure(page>=0,"Cannot show a contact offer.");
            offer.put("page",page);
            int left=remaining(offer,offer.getInt("seconds"));
            ensure(left>0 && messageTo(self,"outpostWingTimeout",signal(offer),left,false),
                "Cannot schedule the original deadline.");
            schedule(self,offer);
            armed=true;
        }
        finally { if (!armed) end(self,offer,true,false); }
    }

    protected static void wingPulse(obj_id self, dictionary event) throws InterruptedException
    {
        dictionary offer=stored(self,IN);
        if (!matches(offer,event) || !event.isInt("step") || event.getInt("step")!=offer.getInt("step")) return;
        boolean keep=false;
        try
        {
            observe(self,offer,false,false);
            schedule(self,offer);
            keep=true;
        }
        finally { if (!keep) end(self,offer,true,false); }
    }

    protected static void wingAccept(obj_id self, dictionary params) throws InterruptedException
    {
        dictionary offer=stored(self,IN);
        if (!currentPage(self,offer,params)) return;
        utils.removeScriptVar(self,IN);
        boolean taken=false;
        try
        {
            if (sui.getIntButtonPressed(params)!=sui.BP_OK) return;
            obj_id target=observe(self,offer,false,true);
            ensure(sameId(target,offer.getObjId("target")),"Contact lost.");
            sendSystemMessage(self,"Wing contact from "+name(offer.getObjId("leader"))+" - "+contact(target)+".",null);
            taken=true;
        }
        finally { end(self,offer,false,taken); }
    }

    protected static void clearWing(obj_id self) throws InterruptedException
    {
        utils.removeScriptVar(self,MENU);
        utils.removeScriptVar(self,SENT);
        if (isIdValid(self) && self.isAuthoritative() && isInWorld(self)) sendDirtyObjectMenuNotification(self);
        closePicker(self,stored(self,PICK));
        dictionary offer=stored(self,IN);
        utils.removeScriptVar(self,IN);
        end(self,offer,true,false);
        if (hasObjVar(self,SELECTOR))
            outpost_personal_contacts.dropHandoff(getStringObjVar(self,SELECTOR),self);
    }
}
