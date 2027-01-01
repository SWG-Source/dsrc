package script.outpost.motion;

import script.dictionary;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.outpost_extension;
import script.library.outpost_motion_comet;
import script.library.outpost_motion_comet.Survey;
import script.library.outpost_release.Entry;

/** The event clock seals all recorded attachments even when the original
 * pilots are offline. A radial read never grants an item or spends a probe. */
public final class survey extends motion_gate
{
    private static final int REPORT = menu_info_types.SERVER_MENU39;

    private static long closes(Entry feature)
    {
        String[] bounds = outpost_extension.binding(feature).value("window").split("/", -1);
        if (bounds.length != 2)
            throw new IllegalArgumentException("Missing survey admission window");
        return Long.parseLong(bounds[1]) * 1000L;
    }

    private static int arm(obj_id self, dictionary data, boolean tick) throws InterruptedException
    {
        try
        {
            Entry e = active(self, "M494");
            if (e != null && (!tick || delivered(self, e, data))
                && deadline(self, e, closes(e), "outpostSurveyDeadline"))
            {
                Survey[] observations = outpost_motion_comet.settle(e.id, self);
                if (tick)
                    for (Survey item : observations)
                        if (item.researcher.isLoaded() && item.researcher.isAuthoritative())
                            tell(item.researcher, "Comet survey closed. Your probe measurement is recorded.");
            }
        }
        catch (IllegalArgumentException | IllegalStateException failure)
        {
            held(self, "M494", failure);
        }
        return SCRIPT_CONTINUE;
    }

    public int OnAttach(obj_id self) throws InterruptedException { return arm(self, null, false); }
    public int OnInitialize(obj_id self) throws InterruptedException { return arm(self, null, false); }
    public int OnAddedToWorld(obj_id self) throws InterruptedException { return arm(self, null, false); }
    public int outpostSurveyDeadline(obj_id self, dictionary data) throws InterruptedException
    {
        return arm(self, data, true);
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        try
        {
            Entry e = active(self, "M494");
            if (e != null && outpost_motion_comet.result(e.id, self, player) != null)
                offerMenu(e, self, player, menu, REPORT, "View my probe observation");
        }
        catch (IllegalArgumentException | IllegalStateException failure)
        {
            held(self, "M494", failure);
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != REPORT)
            return SCRIPT_CONTINUE;
        try
        {
            Entry e = active(self, "M494");
            if (e == null || !chose(e, self, player, item))
                return SCRIPT_CONTINUE;
            if (deadline(self, e, closes(e), "outpostSurveyDeadline"))
                outpost_motion_comet.settle(e.id, self);
            Survey report = outpost_motion_comet.result(e.id, self, player);
            if (report != null)
                tell(player, (report.settled ? "Survey complete. " : "Attached. Awaiting survey closure. ")
                    + "Comet coordinates in metres (" + report.cometLocal.x + ", "
                    + report.cometLocal.y + ", " + report.cometLocal.z + ").");
        }
        catch (IllegalArgumentException | IllegalStateException failure)
        {
            held(self, "M494", failure);
            tell(player, "The survey record needs an owner check.");
        }
        return SCRIPT_CONTINUE;
    }
}
