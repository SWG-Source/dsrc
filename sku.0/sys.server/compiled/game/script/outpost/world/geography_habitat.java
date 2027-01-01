package script.outpost.world;

import java.util.Locale;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.outpost_extension;
import script.library.outpost_geography_ecology.Habitat;
import script.library.outpost_geography_habitat;
import script.library.outpost_geography_habitat.Reading;
import script.library.outpost_release.Entry;
import script.library.outpost_systems_menu;
import script.library.sui;

/** An opt-in reading at a surveyed exterior marker. The server supplies
 * the position, product identity and every field in the displayed result. */
public class geography_habitat extends outpost_systems_menu
{
    private static final int MENU=menu_info_types.SERVER_MENU25;
    private static final String SELECTOR="outpost.geography.habitat";

    private static Entry installed(obj_id self, obj_id player) throws InterruptedException
    {
        if (!isIdValid(self) || !hasObjVar(self,SELECTOR) || !atConsole(player,self)) return null;
        String id=getStringObjVar(self,SELECTOR);
        if (id==null || id.isEmpty()) return null;
        try
        {
            Entry e=outpost_extension.require(id,"M480");
            outpost_extension.authorize(e,self);
            return e;
        }
        catch (IllegalArgumentException unavailable) { return null; }
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        Entry e=installed(self,player);
        try
        {
            if (e!=null && !outpost_geography_habitat.surveyInstalled(e.id,self,player)) e=null;
        }
        catch (IllegalArgumentException unavailable) { e=null; }
        offerMenu(e,self,player,menu,MENU,"Survey the local habitat");
        return SCRIPT_CONTINUE;
    }

    private static String words(String key)
    {
        return key.replace('_',' ').replace('-',' ');
    }

    private static String percent(int rounded)
    {
        return String.format(Locale.ROOT,"%.2f%%",rounded/100.0);
    }

    private static String report(Reading reading)
    {
        Habitat h=reading.habitat;
        StringBuilder text=new StringBuilder("Dominant habitat   ").append(words(h.primary));
        text.append(String.format(Locale.ROOT,"\nLocation   (%.2f, %.2f)\nElevation   %.2f m",
            h.xCm/100.0,h.zCm/100.0,h.altitudeCm/100.0));
        text.append("\nSurveyed moisture   ").append(percent(h.moisture));
        text.append("\n\nHabitat blend");
        String[] labels=h.names();
        int[] mix=h.mixture();
        for (int i=0;i<labels.length;i++)
            if (mix[i]>0) text.append('\n').append(words(labels[i])).append("   ").append(percent(mix[i]));
        text.append("\n\nSurface and vegetation match the survey.");
        text.append("\nWildlife nearby   ").append(words(reading.wildlife));
        text.append("\nResource   ").append(words(reading.resourceClass)).append("   ").append(percent(reading.concentrationBp));
        text.append("\n\nOnly this site was checked. Survey revision ").append(reading.revision).append('.');
        return text.toString();
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item!=MENU) return SCRIPT_CONTINUE;
        Entry e=installed(self,player);
        if (!chose(e,self,player,item)) return SCRIPT_CONTINUE;
        try
        {
            Reading reading=outpost_geography_habitat.inspectHabitat(e.id,self,player);
            sui.msgbox(self,player,report(reading));
        }
        catch (IllegalArgumentException unavailable)
        {
            tell(player,"This station could not confirm the local habitat. Check again when the site is active.");
            CustomerServiceLog("outpost-geography","Habitat survey held at "+self+" for "+e.id);
        }
        return SCRIPT_CONTINUE;
    }
}
