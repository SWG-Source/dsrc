package script.library;

import script.dictionary;
import script.draft_schematic;

public class invasion_missile extends script.base_script
{
    private static final String TABLE = "datatables/space/missiles.iff";
    private static final String DRAFT = "object/draft_schematic/space/weapon/missile/wpn_";
    private static final int FIRST_SPACE_BOMB = 12;
    private static final int PLAYER_TYPES = 14;
    private static final int MIN_DAMAGE = 0;
    private static final int MAX_DAMAGE = 1;
    private static final int SHIELD = 2;
    private static final int ARMOR = 3;
    private static final int REFIRE = 4;
    private static final String[] STATS = {
        "fltMinDamage", "fltMaxDamage", "fltShieldEffectiveness", "fltArmorEffectiveness", "fltRefireRate"
    };

    // Cache only validated draft bounds. Each shot rolls its own stats.
    private static final draft_schematic.attribute[][] profiles = new draft_schematic.attribute[PLAYER_TYPES][];
    private static final float[] cumulative = new float[PLAYER_TYPES];
    private static int loaded;

    private static draft_schematic.attribute[] readProfile(int type) throws InterruptedException
    {
        dictionary row = dataTableGetRow(TABLE, type);
        if (row == null || !Integer.valueOf(type).equals(row.get("missile_type_id")))
        {
            return null;
        }
        String name = row.getString("name");
        if (name == null || !name.startsWith("player_") || name.startsWith("player_spacebomb_") != (type >= FIRST_SPACE_BOMB))
        {
            return null;
        }
        String path = DRAFT + name.substring("player_".length()).replace("_mk", "_missile_mk") + ".iff";
        draft_schematic draft = getSchematicData(path);
        if (draft == null || draft.getAttribs() == null)
        {
            return null;
        }
        draft_schematic.attribute[] stats = new draft_schematic.attribute[STATS.length];
        for (draft_schematic.attribute attr : draft.getAttribs())
        {
            if (attr == null || attr.name == null)
            {
                return null;
            }
            for (int i = 0; i < STATS.length; ++i)
            {
                if (STATS[i].equalsIgnoreCase(attr.name.getAsciiId()))
                {
                    if (stats[i] != null || !(attr.minValue >= 0 && attr.minValue <= attr.maxValue && Float.isFinite(attr.maxValue)))
                    {
                        return null;
                    }
                    stats[i] = attr;
                    break;
                }
            }
        }
        for (draft_schematic.attribute stat : stats)
        {
            if (stat == null)
            {
                return null;
            }
        }
        if (stats[REFIRE].minValue <= 0 || stats[MAX_DAMAGE].maxValue <= 0 ||
            stats[MIN_DAMAGE].minValue > stats[MAX_DAMAGE].minValue || stats[MIN_DAMAGE].maxValue > stats[MAX_DAMAGE].maxValue)
        {
            return null;
        }
        return stats;
    }

    private static synchronized boolean loadProfiles(int count) throws InterruptedException
    {
        while (loaded < count)
        {
            draft_schematic.attribute[] stats = readProfile(loaded);
            if (stats == null)
            {
                return false;
            }
            // Weight each type by the expected midpoint of its raw damage roll.
            float weight = (stats[MIN_DAMAGE].minValue + stats[MIN_DAMAGE].maxValue +
                            stats[MAX_DAMAGE].minValue + stats[MAX_DAMAGE].maxValue) / 4.0f;
            profiles[loaded] = stats;
            cumulative[loaded] = weight + (loaded == 0 ? 0.0f : cumulative[loaded - 1]);
            ++loaded;
        }
        return true;
    }

    private static float rollRating(draft_schematic.attribute stat)
    {
        return rand(stat.minValue, stat.maxValue) * 0.001f;
    }

    public static dictionary roll(boolean gunship) throws InterruptedException
    {
        int count = gunship ? PLAYER_TYPES : FIRST_SPACE_BOMB;
        if (!loadProfiles(count))
        {
            return null;
        }
        float pick = rand(0.0f, cumulative[count - 1]);
        int type = 0;
        while (type < count - 1 && pick >= cumulative[type])
        {
            ++type;
        }
        draft_schematic.attribute[] stats = profiles[type];
        // Some draft ranges overlap. One quality roll keeps minimum and maximum ordered.
        float quality = rand();
        float low = stats[MIN_DAMAGE].minValue + quality * (stats[MIN_DAMAGE].maxValue - stats[MIN_DAMAGE].minValue);
        float high = stats[MAX_DAMAGE].minValue + quality * (stats[MAX_DAMAGE].maxValue - stats[MAX_DAMAGE].minValue);
        dictionary shot = new dictionary();
        shot.put("type", type);
        shot.put("damage", rand(low, high));
        shot.put("shield", rollRating(stats[SHIELD]));
        shot.put("armor", rollRating(stats[ARMOR]));
        shot.put("refire", rollRating(stats[REFIRE]));
        return shot;
    }
}
