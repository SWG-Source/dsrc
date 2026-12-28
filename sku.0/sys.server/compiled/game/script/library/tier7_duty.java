package script.library;

import script.*;
import java.util.ArrayList;

public class tier7_duty extends script.base_script
{
    // Each response belongs to one station. The faction suffix names the employer.
    private static final String[][] DUTIES = {
        {"conversation/station_corellia", "s_299", "corellia_imperial_tier7"},
        {"conversation/station_corellia", "s_301", "corellia_rebel_tier7"},
        {"conversation/station_dantooine", "s_302", "dantooine_imperial_tier7"},
        {"conversation/station_dantooine", "s_300", "dantooine_rebel_tier7"},
        {"conversation/station_dantooine", "s_303", "dantooine_void_wing_tier7"},
        {"conversation/station_dathomir", "s_237", "dathomir_imperial_tier7"},
        {"conversation/station_dathomir", "s_236", "dathomir_rebel_tier7"},
        {"conversation/station_dathomir", "s_238", "dathomir_hidden_dagger_tier7"},
        {"conversation/station_endor", "s_124", "endor_imperial_tier7"},
        {"conversation/station_endor", "s_123", "endor_rebel_tier7"},
        {"conversation/station_endor", "s_125", "endor_blacksun_tier7"},
        {"conversation/station_lok", "s_144", "lok_imperial_tier7"},
        {"conversation/station_lok", "s_143", "lok_rebel_tier7"},
        {"conversation/station_naboo", "s_202", "naboo_imperial_tier7"},
        {"conversation/station_naboo", "s_203", "naboo_rebel_tier7"},
        {"conversation/station_tatooine", "s_183", "tatooine_imperial_tier7"},
        {"conversation/station_tatooine", "s_185", "tatooine_rebel_tier7"},
        {"conversation/station_yavin4", "s_301", "yavin_imperial_tier7"},
        {"conversation/station_yavin4", "s_303", "yavin_rebel_tier7"}
    };

    private static boolean canTakeDuty(obj_id player, obj_id station) throws InterruptedException
    {
        obj_id ship = space_transition.getContainingShip(player);
        if (!isIdValid(ship) || getPilotId(ship) != player || !features.isSpaceEdition(player))
        {
            return false;
        }
        float distance = getDistance(station, ship);
        return distance >= 0 && distance <= space_transition.STATION_COMM_MAX_DISTANCE
                && space_flags.hasCompletedTierFour(player) && !space_quest._hasDutyQuest(player);
    }

    private static boolean eligible(obj_id player, String duty) throws InterruptedException
    {
        if (duty.endsWith("_imperial_tier7"))
        {
            return space_flags.isImperialPilot(player) || space_flags.isImperialHelperPilot(player);
        }
        if (duty.endsWith("_rebel_tier7"))
        {
            return space_flags.isRebelPilot(player) || space_flags.isRebelHelperPilot(player);
        }
        return space_flags.hasAnyPilotSkill(player);
    }

    public static string_id[] offer(obj_id player, obj_id station, String file, string_id[] existing) throws InterruptedException
    {
        if (!canTakeDuty(player, station))
        {
            return existing;
        }
        ArrayList<string_id> choices = new ArrayList<>(java.util.Arrays.asList(existing));
        for (String[] duty : DUTIES)
        {
            if (file.equals(duty[0]) && eligible(player, duty[2]))
            {
                choices.add(new string_id(file, duty[1]));
            }
        }
        return choices.toArray(new string_id[0]);
    }

    public static boolean accept(obj_id player, obj_id station, String file, string_id response) throws InterruptedException
    {
        for (String[] duty : DUTIES)
        {
            if (file.equals(duty[0]) && response.equals(duty[1]))
            {
                // The pilot, station range or duty slot may have changed while the menu was open.
                if (canTakeDuty(player, station) && eligible(player, duty[2]))
                {
                    space_quest.grantQuest(player, "destroy_duty", duty[2]);
                }
                return true;
            }
        }
        return false;
    }

    private static final String HERO_TABLE = "datatables/npc/space/space_gcw_hero.iff";
    private static final String[] IMPERIAL = {
        "darth_vader", "maarek_stele", "chiraneau", "cive_rashon", "ds1814",
        "iran_ryad", "soontir_fel", "turr_phennir", "vindoo_barvel", "mara_jade"
    };
    private static final String[] REBEL = {
        "arhul_narra", "arvel_crynyd", "derek_klivian", "jan_ors", "keyan_farlander",
        "pash_cracken", "tarrin_datch", "tycho_celchu", "wedge_antilles", "luke_skywalker"
    };
    private static final String[] NEUTRAL = {
        "boba_fett", "lando", "beedo", "dengar", "tyber_zann", "zardra", "bossk"
    };

    public static obj_id createAce(String bossType, transform position) throws InterruptedException
    {
        String[] roster;
        switch (bossType)
        {
            case "ace_imperial": roster = IMPERIAL; break;
            case "ace_rebel": roster = REBEL; break;
            case "ace_neutral": roster = NEUTRAL; break;
            default: return null;
        }
        // Use the battle roster for names and craft only. Duty owns every target's death.
        ArrayList<dictionary> candidates = new ArrayList<>();
        for (String hero : roster)
        {
            int row = dataTableSearchColumnForString(hero, 0, HERO_TABLE);
            dictionary pilot = row < 0 ? null : dataTableGetRow(HERO_TABLE, row);
            if (pilot != null && hero.equals(pilot.getString("hero_name")) && validAce(pilot, bossType))
            {
                candidates.add(pilot);
            }
        }
        // A failed spawn must never occupy a mission slot. Draw again without replacement.
        while (!candidates.isEmpty())
        {
            dictionary pilot = candidates.remove(rand(0, candidates.size() - 1));
            obj_id ship = space_create.createShipHyperspace(pilot.getString("ship_template"), position);
            if (!isIdValid(ship))
            {
                continue;
            }
            if (!isGameObjectTypeOf(getGameObjectType(ship), GOT_ship))
            {
                destroyObject(ship);
                continue;
            }
            setName(ship, new string_id("space/ship_names", pilot.getString("ship_name")));
            setObjVar(ship, "ace_name", pilot.getString("hero_name"));
            return ship;
        }
        // The duty script clears the incomplete wave and aborts without paying for it.
        return null;
    }

    private static boolean validAce(dictionary pilot, String bossType) throws InterruptedException
    {
        String side = pilot.getString("faction");
        String name = pilot.getString("ship_name");
        String key = pilot.getString("ship_template");
        if (!bossType.equals("ace_" + side) || name == null || !name.startsWith(bossType + "_")
                || key == null || key.isEmpty())
        {
            return false;
        }
        // All approved duty Aces have an exact mobile and hull key. Neutral craft fly as pirates.
        dictionary mobile = dataTableGetRow(space_create.SHIP_DATATABLE, key);
        String faction = "neutral".equals(side) ? "pirate" : side;
        if (mobile == null || !key.equals(mobile.getString("strIndex")) || !key.equals(mobile.getString("strShip"))
                || !faction.equals(mobile.getString("space_faction")))
        {
            return false;
        }
        String ai = mobile.getString("strPilot");
        return ai != null && !ai.isEmpty() && dataTableSearchColumnForString(ai, 0, "datatables/ship/pilottype.iff") >= 0;
    }
}
