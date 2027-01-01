package script.outpost.personal;

import script.dictionary;
import script.location;
import script.obj_id;
import script.library.outpost_personal_survey;
import script.library.outpost_extension;
import script.library.outpost_release.Entry;
import script.library.sui;
import script.library.utils;

/** Optional observer on an enrolled character. Always preserve stock waypoint and quest handling. */
public final class records extends script.base_script
{
    public int surveyComplete(obj_id self, dictionary params) throws InterruptedException
    {
        if (params == null || !params.containsKey("outpostOrigin") || !params.containsKey("outpostTool") ||
            !params.containsKey("outpostMeasuredAt") || !params.containsKey("resource_type") ||
            !params.containsKey("resource_class") || !params.containsKey("resource_type_object") ||
            !params.containsKey("efficiency"))
            return SCRIPT_CONTINUE;
        obj_id tool = params.getObjId("outpostTool");
        obj_id epoch = params.getObjId("resource_type_object");
        location origin = params.getLocation("outpostOrigin");
        location here = getLocation(self);
        String name = params.getString("resource_type");
        String type = params.getString("resource_class");
        int time = params.getInt("outpostMeasuredAt");
        float measured = params.getFloat("efficiency");
        if (origin == null || here == null || !origin.equals(here) || !isInWorldCell(self) ||
            isIdValid(origin.cell) || origin.area == null || !origin.area.equals(here.area) ||
            !isIdValid(tool) || !utils.isNestedWithin(tool, self) ||
            !hasScript(tool, "item.survey_tool.survey_tool_script") || !isIdValid(epoch) ||
            name == null || type == null || !epoch.equals(getResourceTypeByName(name)) ||
            !isResourceDerivedFrom(epoch, type) || time <= 0 || time > getCalendarTime() ||
            !Float.isFinite(measured) || measured < 0 || Float.compare(measured, getResourceEfficiency(epoch, here)) != 0)
            return SCRIPT_CONTINUE;
        if (hasObjVar(self, "outpost.personalSurvey"))
        {
            try
            {
                outpost_personal_survey.recordSurvey(getStringObjVar(self, "outpost.personalSurvey"),
                    self, epoch, name, type, measured, time);
            }
            catch (IllegalArgumentException unavailable)
            {
                // This can be an ordinary survey outside the approved deposit.
            }
        }
        if (hasObjVar(self, "outpost.personalChart"))
        {
            try
            {
                outpost_personal_survey.surveySquare(getStringObjVar(self, "outpost.personalChart"), self);
            }
            catch (IllegalArgumentException unavailable)
            {
                // An unapproved projection must leave the original mask untouched.
            }
        }
        return SCRIPT_CONTINUE;
    }

private static final String OPEN = "outpost.personalView.chart";

    /** Read only through a live, enrolled tool in the same character's possession. */
    private static Entry active(obj_id actor, obj_id tool, String feature, String id, String pin)
        throws InterruptedException
    {
        boolean log = "M155".equals(feature);
        if ((!log && !"M490".equals(feature)) || !isIdValid(tool) || !utils.isNestedWithin(tool,actor) ||
            !hasScript(tool,"outpost.personal.field_notes") || !hasScript(tool,"item.survey_tool.survey_tool_script"))
            return null;
        String selector = log ? "outpost.personalSurvey" : "outpost.personalChart";
        if (!hasObjVar(actor,selector) || !hasObjVar(tool,selector) || id == null ||
            !id.equals(getStringObjVar(actor,selector)) || !id.equals(getStringObjVar(tool,selector))) return null;
        Entry rule = outpost_extension.require(id,feature);
        outpost_extension.authorize(rule,actor);
        String key = "outpost.extensions." + rule.value("scope");
        return rule.fingerprint.equals(pin) && hasObjVar(tool,key + ".entry") && hasObjVar(tool,key + ".pin") &&
            id.equals(getStringObjVar(tool,key + ".entry")) && pin.equals(getStringObjVar(tool,key + ".pin")) ? rule : null;
    }

    private static void journal(obj_id actor, Entry rule) throws InterruptedException
    {
        outpost_personal_survey.Observation[] rows = outpost_personal_survey.observations(rule.id,actor);
        if (rows.length == 0)
        {
            sendSystemMessage(actor,"No readings saved. Complete a survey at the approved deposit.",null);
            return;
        }
        String[] labels = new String[rows.length];
        for (int i=0; i<rows.length; ++i)
        {
            outpost_personal_survey.Observation o = rows[i];
            String percentage = java.math.BigDecimal.valueOf((double)o.concentration).movePointRight(2)
                .setScale(2,java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
            labels[i] = (o.historical ? "Historical" : "Active") + "   " + o.resource + " #" + o.epoch +
                "   " + percentage + "%   " + o.scene + "  " + Math.round(o.x) + ", " + Math.round(o.z) +
                "   " + getCalendarTimeStringLocal(o.time);
        }
        int page = sui.listbox(actor,actor,"Newest first. Historical readings belong to earlier deposits.",
            sui.OK_ONLY,"Field records",labels,"noHandler",true,false);
        if (page < 0) sendSystemMessage(actor,"Field records could not open. Please try again.",null);
    }

    private static void chart(obj_id actor, obj_id tool, Entry rule, String path) throws InterruptedException
    {
        outpost_personal_survey.Window view = outpost_personal_survey.surveyWindow(rule.id,actor,path);
        if (utils.hasScriptVar(actor,OPEN))
        {
            String[] last = utils.getStringArrayScriptVar(actor,OPEN);
            utils.removeScriptVar(actor,OPEN);
            if (last != null && last.length > 0) sui.closeSUI(actor,Integer.parseInt(last[0]));
        }
        String prompt = view.surveyed + " of " + view.total + " cells surveyed. Only fully surveyed areas show coordinates. " +
            "Select a section to zoom in. Selecting a single cell returns to the overview.";
        int pid = sui.listbox(actor,actor,prompt,sui.OK_CANCEL,"Survey chart   " + view.scene,
            view.labels,"outpostZoomChart",true,false);
        if (pid < 0)
        {
            sendSystemMessage(actor,"Survey chart could not open. Please try again.",null);
            return;
        }
        String[] pending = new String[4 + view.paths.length];
        pending[0] = Integer.toString(pid);
        pending[1] = Long.toString(tool.getValue());
        pending[2] = rule.id;
        pending[3] = rule.fingerprint;
        System.arraycopy(view.paths,0,pending,4,view.paths.length);
        if (!utils.setScriptVar(actor,OPEN,pending)) sui.closeSUI(actor,pid);
    }

    public int outpostOpenNotes(obj_id self, dictionary data) throws InterruptedException
    {
        if (data == null || !data.isObjId("tool") || !data.isString("feature") ||
            !data.isString("entry") || !data.isString("pin")) return SCRIPT_CONTINUE;
        try
        {
            obj_id tool = data.getObjId("tool");
            String feature = data.getString("feature");
            Entry rule = active(self,tool,feature,data.getString("entry"),data.getString("pin"));
            if (rule == null) return SCRIPT_CONTINUE;
            if ("M155".equals(feature)) journal(self,rule);
            else chart(self,tool,rule,"");
        }
        catch (IllegalArgumentException unavailable) { sendSystemMessage(self,"The survey record needs review.",null); }
        return SCRIPT_CONTINUE;
    }

    public int outpostZoomChart(obj_id self, dictionary data) throws InterruptedException
    {
        if (data == null || !data.isObjId("player") || !self.equals(sui.getPlayerId(data)) ||
            !data.isInt("pageId") || !utils.hasScriptVar(self,OPEN)) return SCRIPT_CONTINUE;
        String[] pending = utils.getStringArrayScriptVar(self,OPEN);
        if (pending == null || pending.length < 5 || !Integer.toString(data.getInt("pageId")).equals(pending[0]) ||
            !utils.removeScriptVar(self,OPEN) || sui.getIntButtonPressed(data) != sui.BP_OK) return SCRIPT_CONTINUE;
        int row = sui.getListboxSelectedRow(data);
        if (row < 0 || row >= pending.length-4) return SCRIPT_CONTINUE;
        try
        {
            obj_id tool = obj_id.getObjId(Long.parseLong(pending[1]));
            Entry rule = active(self,tool,"M490",pending[2],pending[3]);
            if (rule != null) chart(self,tool,rule,pending[4+row]);
        }
        catch (IllegalArgumentException unavailable) { sendSystemMessage(self,"Reopen the chart with an enrolled tool.",null); }
        return SCRIPT_CONTINUE;
    }

    public int OnLogin(obj_id self) throws InterruptedException
    {
        utils.removeScriptVar(self,OPEN);
        return SCRIPT_CONTINUE;
    }
}
