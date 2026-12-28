package script.event.endgame;

import script.dictionary;
import script.library.atmospheric_base_turret;
import script.library.atmospheric_target_practice;
import script.library.factions;
import script.library.holiday;
import script.library.prose;
import script.library.space_transition;
import script.library.utils;
import script.location;
import script.obj_id;
import script.string_id;

public class endor_shield extends script.base_script
{
    private static final String GENERATOR = "object/tangible/lair/base/eow_imperial_power_gen.iff";
    private static final String OBJECTIVES = "endgame.generators";
    private static final String LOSSES = "endgame.generatorLosses";
    private static final String DOWN = "endgame.shieldDown";
    static final String CONTROLLER = "endgame.generatorController";
    static final String REPLAY = "endgame.shieldReplay";
    private static final String[] COMMS = {
        "endorthreegeneratorleft", "endortwogeneratorleft", "endoronegeneratorleft", "endorrebelvictory"
    };

    // Estimated X, Z and yaw from the filmed corridors and the final Endor fort transforms.
    private static final float[][] SITES = {
        {636, -4626, -55}, // Estimate west of the central divider, on the courtyard side of the west guardhouse
        {657, -4607, -55}, // Estimate in the north lane between the parallel walls
        {692, -4647, -55}, // Estimate in the east lane between the two southern guardhouses
        {664, -4654, -55}  // Estimate northeast of the tower, between the southern walls
    };

    static int currentReplay()
    {
        if (!holiday.isEndgameRestartStage())
        {
            return -1;
        }
        obj_id state = holiday.getEndgameStateObject();
        return isIdValid(state) && hasObjVar(state, holiday.ENDGAME_FREEZE_TIME_OBJVAR)
                ? getIntObjVar(state, holiday.ENDGAME_FREEZE_TIME_OBJVAR) : -1;
    }

    public int OnInitialize(obj_id self) throws InterruptedException
    {
        if (!hasMessageTo(self, "updateShield"))
        {
            messageTo(self, "updateShield", null, 1, false);
        }
        return SCRIPT_CONTINUE;
    }

    // Like the nearby walker, this one marker loads at score freeze and deploys only at restart.
    public int updateShield(obj_id self, dictionary params) throws InterruptedException
    {
        int replay = currentReplay();
        if (hasObjVar(self, OBJECTIVES) && (replay < 0 || replay != getIntObjVar(self, REPLAY)))
        {
            clearShield(self);
        }
        if (replay >= 0 && !hasObjVar(self, OBJECTIVES))
        {
            deploy(self, replay);
        }
        if (holiday.isEndgameActive())
        {
            messageTo(self, "updateShield", null, 5, false);
        }
        return SCRIPT_CONTINUE;
    }

    private void deploy(obj_id self, int replay) throws InterruptedException
    {
        int hp = utils.getIntConfigSetting("GameServer", "endgameEndorGeneratorHitpoints");
        if (hp <= 0)
        {
            hp = 5000000;
        }
        obj_id[] generators = new obj_id[SITES.length];
        for (int i = 0; i < SITES.length; i++)
        {
            float[] site = SITES[i];
            location here = new location(site[0], getHeightAtLocation(site[0], site[1]), site[1], "endor");
            obj_id generator = createObject(GENERATOR, here);
            generators[i] = generator;
            if (!isIdValid(generator) || !setYaw(generator, site[2]) ||
                !setMaxHitpoints(generator, hp) || !setHitpoints(generator, hp) ||
                !setObjVar(generator, CONTROLLER, self) || !setObjVar(generator, REPLAY, replay) ||
                !setCondition(generator, atmospheric_base_turret.CONDITION_ATMOSPHERIC_HQ_TURRET) ||
                attachScript(generator, "event.endgame.endor_generator") != SCRIPT_CONTINUE)
            {
                // Never start with a partial objective set. Cleanup does not report combat losses.
                removeGenerators(generators, 0);
                return;
            }
            factions.setFaction(generator, "Imperial");
            pvpSetAttackableOverride(generator, true);
            updateNetworkTriggerVolume(generator, atmospheric_target_practice.VISIBILITY_RANGE);
        }
        if (!setObjVar(self, REPLAY, replay) || !setObjVar(self, LOSSES, 0) ||
            !setObjVar(self, DOWN, false) || !setObjVar(self, OBJECTIVES, generators))
        {
            removeGenerators(generators, 0);
            clearShield(self);
        }
    }

    public int generatorDisabled(obj_id self, dictionary params) throws InterruptedException
    {
        int replay = currentReplay();
        if (replay < 0 || params == null || !hasObjVar(self, OBJECTIVES) || replay != getIntObjVar(self, REPLAY))
        {
            return SCRIPT_CONTINUE;
        }
        // Keep the original IDs through victory. A replay has new IDs, even on a same-second stop.
        obj_id[] generators = getObjIdArrayObjVar(self, OBJECTIVES);
        obj_id generator = params.getObjId("generator");
        int losses = getIntObjVar(self, LOSSES);
        for (int i = 0; i < generators.length; i++)
        {
            if ((losses & (1 << i)) != 0 || generator == null || !generator.equals(generators[i]))
            {
                continue;
            }
            losses |= 1 << i;
            setObjVar(self, LOSSES, losses);
            int count = Integer.bitCount(losses);
            if (count == generators.length)
            {
                setObjVar(self, DOWN, true);
            }
            dictionary comm = new dictionary();
            comm.put("replay", replay);
            comm.put("loss", count);
            // The planet relay includes seated players across authorities. Its built-in radius is 3D.
            messageToPlayersOnPlanet("endorShieldComm", comm, 0, null, -1, false);
            destroyObject(generator);
            break;
        }
        return SCRIPT_CONTINUE;
    }

    public static void deliverComm(obj_id player, dictionary params) throws InterruptedException
    {
        int replay = currentReplay();
        if (replay < 0 || params == null || params.getInt("replay") != replay)
        {
            return;
        }
        int loss = params.getInt("loss");
        obj_id ship = space_transition.getContainingShip(player);
        location here = getWorldLocation(isIdValid(ship) ? ship : player);
        if (loss < 1 || loss > COMMS.length || here == null || !"endor".equals(here.area))
        {
            return;
        }
        float dx = here.x - 660.879f;
        float dz = here.z + 4633.47f;
        if (dx * dx + dz * dz <= 512.0f * 512.0f)
        {
            String portrait = loss == COMMS.length ? "object/mobile/dressed_rebel_trooper_human_male_01.iff"
                                                   : "object/mobile/dressed_stormtrooper_m.iff";
            // Negative duration queues a dismissible client comm with one automatic chat entry.
            commPlayers(player, portrait, "", -1.0f, player, prose.getPackage(new string_id("eow", COMMS[loss - 1])));
        }
    }

    private void removeGenerators(obj_id[] generators, int losses) throws InterruptedException
    {
        for (int i = 0; i < generators.length; i++)
        {
            if ((losses & (1 << i)) == 0 && isIdValid(generators[i]))
            {
                destroyObject(generators[i]);
            }
        }
    }

    private int clearShield(obj_id self) throws InterruptedException
    {
        obj_id[] generators = getObjIdArrayObjVar(self, OBJECTIVES);
        int losses = getIntObjVar(self, LOSSES);
        removeObjVar(self, OBJECTIVES);
        removeObjVar(self, REPLAY);
        removeObjVar(self, LOSSES);
        removeObjVar(self, DOWN);
        if (generators != null)
        {
            removeGenerators(generators, losses);
        }
        return SCRIPT_CONTINUE;
    }

    public int OnUnloadedFromMemory(obj_id self) throws InterruptedException
    {
        return clearShield(self);
    }

    public int OnDestroy(obj_id self) throws InterruptedException
    {
        return clearShield(self);
    }
}
