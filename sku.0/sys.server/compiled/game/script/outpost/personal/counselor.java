package script.outpost.personal;

import java.util.Arrays;
import script.dictionary;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.expertise;
import script.library.outpost_extension;
import script.library.outpost_personal_builds;
import script.library.outpost_personal_builds.Consultation;
import script.library.outpost_personal_builds.Preset;
import script.library.outpost_release.Entry;
import script.library.outpost_systems_menu;
import script.library.sui;
import script.library.utils;

/** On a stock profession counselor and the enrolled character. This route only
 * saves or inspects choices. It never spends credits or changes allocation. */
public final class counselor extends outpost_systems_menu
{
    private static final String SELECTOR = "outpost.personalPresets";
    private static final String OPEN = "outpost.personal.presetsOpen";
    private static final int PRESETS = menu_info_types.SERVER_MENU37;

    private static Entry active(obj_id self, obj_id other) throws InterruptedException
    {
        if (!isIdValid(other) || !other.isAuthoritative() || !hasScript(other,"outpost.personal.counselor") ||
            !hasObjVar(self,SELECTOR) || !hasObjVar(other,SELECTOR)) return null;
        Entry e = outpost_extension.require(getStringObjVar(self,SELECTOR),"M114");
        outpost_extension.authorize(e,self);
        String prefix = "outpost.extensions." + e.value("scope");
        return e.id.equals(getStringObjVar(other,SELECTOR)) &&
            hasObjVar(other,prefix+".entry") && e.id.equals(getStringObjVar(other,prefix+".entry")) &&
            hasObjVar(other,prefix+".pin") && e.fingerprint.equals(getStringObjVar(other,prefix+".pin")) ? e : null;
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        if (isPlayer(self) || !hasScript(self,"conversation.respecseller") || !atConsole(player,self))
            return SCRIPT_CONTINUE;
        try
        {
            Entry e = active(self,player);
            if (e != null) offerMenu(e,self,player,menu,PRESETS,"Expertise presets");
        }
        catch (IllegalArgumentException unavailable) { /* Keep the stock conversation. */ }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (isPlayer(self) || item != PRESETS || !atConsole(player,self)) return SCRIPT_CONTINUE;
        try
        {
            Entry e = active(self,player);
            if (e == null || !chose(e,self,player,item)) return SCRIPT_CONTINUE;
            dictionary d = new dictionary();
            d.put("counselor",self);
            d.put("pin",e.fingerprint);
            if (!messageTo(player,"outpostOpenBuilds",d,0.0f,false)) tell(player,"Could not open expertise presets.");
        }
        catch (IllegalArgumentException unavailable) { tell(player,"The counselor is unavailable."); }
        return SCRIPT_CONTINUE;
    }

    private static void savePage(obj_id player, int page, String[] state) throws InterruptedException
    {
        if (page >= 0)
        {
            state[0] = Integer.toString(page);
            if (utils.setScriptVar(player,OPEN,state)) return;
            sui.closeSUI(player,page);
        }
        tell(player,"The expertise window could not open. Please try again.");
    }

    public int outpostOpenBuilds(obj_id self, dictionary data) throws InterruptedException
    {
        if (!isPlayer(self) || data == null || !data.isObjId("counselor") || !data.isString("pin"))
            return SCRIPT_CONTINUE;
        obj_id coach = data.getObjId("counselor");
        try
        {
            Entry e = active(self,coach);
            if (e == null || !e.fingerprint.equals(data.getString("pin"))) return SCRIPT_CONTINUE;
            Consultation view = outpost_personal_builds.inspectBuild(e.id,self,coach,0);
            if (utils.hasScriptVar(self,OPEN))
            {
                String[] old = utils.getStringArrayScriptVar(self,OPEN);
                utils.removeScriptVar(self,OPEN);
                if (old != null && old.length > 0) sui.closeSUI(self,Integer.parseInt(old[0]));
            }
            String[] state = new String[4+view.slots];
            state[1] = Long.toString(coach.getValue());
            state[2] = e.fingerprint;
            state[3] = "list";
            String[] rows = new String[view.slots*2];
            for (int i=0; i<view.slots; ++i)
            {
                Preset p = outpost_personal_builds.loadBuild(e.id,self,i+1);
                String label = p == null ? "Empty" : p.name + "   " + p.profession;
                state[4+i] = Integer.toString(p == null ? 0 : p.revision);
                rows[2*i] = "Inspect " + (i+1) + "   " + label;
                rows[2*i+1] = (p == null ? "Save current allocation to " : "Replace with current allocation in ") + (i+1);
            }
            int page = sui.listbox(self,self,"Inspect a saved build or record your current skills. Saving changes only the selected preset.",
                sui.OK_CANCEL,"Expertise presets",rows,"outpostChooseBuild",true,false);
            savePage(self,page,state);
        }
        catch (IllegalArgumentException unavailable) { tell(self,"Return to the counselor and check your profession."); }
        return SCRIPT_CONTINUE;
    }

    private static String[] consume(obj_id self, dictionary data, String action) throws InterruptedException
    {
        if (data == null || !data.isObjId("player") || !self.equals(sui.getPlayerId(data)) ||
            !data.isInt("pageId") || !utils.hasScriptVar(self,OPEN)) return null;
        String[] state = utils.getStringArrayScriptVar(self,OPEN);
        if (state == null || state.length < 5 || !action.equals(state[3]) ||
            !Integer.toString(data.getInt("pageId")).equals(state[0]) || !utils.removeScriptVar(self,OPEN) ||
            sui.getIntButtonPressed(data) != sui.BP_OK) return null;
        return state;
    }

    private static String allocation(obj_id player) throws InterruptedException
    {
        String[] current = expertise.getExpertiseAllocation(player);
        if (current == null || current.length == 0 || current.length > 128) throw new IllegalArgumentException();
        Arrays.sort(current);
        return getSkillTemplate(player) + ":" + String.join(",",current);
    }

    public int outpostChooseBuild(obj_id self, dictionary data) throws InterruptedException
    {
        String[] state = consume(self,data,"list");
        if (state == null) return SCRIPT_CONTINUE;
        try
        {
            obj_id coach = obj_id.getObjId(Long.parseLong(state[1]));
            Entry e = active(self,coach);
            if (e == null || !e.fingerprint.equals(state[2])) return SCRIPT_CONTINUE;
            int row = sui.getListboxSelectedRow(data);
            if (row < 0 || row >= (state.length-4)*2) return SCRIPT_CONTINUE;
            int slot = row/2 + 1;
            Consultation details = outpost_personal_builds.inspectBuild(e.id,self,coach,slot);
            Preset saved = outpost_personal_builds.loadBuild(e.id,self,slot);
            String revision = state[slot+3];
            if (Integer.parseInt(revision) != (saved == null ? 0 : saved.revision))
                throw new IllegalArgumentException();
            if ((row & 1) == 0)
            {
                if (saved == null) tell(self,"This preset is empty.");
                else
                {
                    String summary = details.outdated ? "Review unavailable choices before respecifying." :
                        "The native allocator checks final eligibility.";
                    summary += " Current reallocation fee " + details.fee + " credits. Your skills are unchanged.";
                    if (sui.listbox(self,self,summary,sui.OK_ONLY,saved.name,details.skills,"noHandler",true,false) < 0)
                        tell(self,"The preset could not open.");
                }
            }
            else
            {
                String[] receipt = {"",state[1],state[2],"save",Integer.toString(slot),revision,allocation(self)};
                String prompt = saved == null ? "Save your current allocation." : "Replace the saved build “" + saved.name + "”.";
                int page = sui.inputbox(self,self,prompt+" Name it using letters, digits, spaces, hyphens or underscores.",
                    "Save preset " + slot,"outpostSaveBuild",40,true,saved == null ? "" : saved.name);
                savePage(self,page,receipt);
            }
        }
        catch (IllegalArgumentException unavailable) { tell(self,"Check your active expertise and reopen the counselor."); }
        return SCRIPT_CONTINUE;
    }

    public int outpostSaveBuild(obj_id self, dictionary data) throws InterruptedException
    {
        String[] state = consume(self,data,"save");
        if (state == null || state.length != 7) return SCRIPT_CONTINUE;
        try
        {
            obj_id coach = obj_id.getObjId(Long.parseLong(state[1]));
            Entry e = active(self,coach);
            if (e == null || !e.fingerprint.equals(state[2]) || !state[6].equals(allocation(self)))
                throw new IllegalArgumentException();
            int slot = Integer.parseInt(state[4]);
            outpost_personal_builds.inspectBuild(e.id,self,coach,slot);
            Preset p = outpost_personal_builds.saveBuild(e.id,self,slot,sui.getInputBoxText(data),Integer.parseInt(state[5]));
            tell(self,"Saved preset " + slot + "   " + p.name);
        }
        catch (IllegalArgumentException unavailable) { tell(self,"No preset was saved. Recheck the name, skills and counselor."); }
        return SCRIPT_CONTINUE;
    }

    public int OnLogin(obj_id self) throws InterruptedException
    {
        if (isPlayer(self)) utils.removeScriptVar(self,OPEN);
        return SCRIPT_CONTINUE;
    }
}
