package script.city;

import script.dictionary;
import script.library.ai_lib;
import script.library.create;
import script.library.gcw;
import script.library.utils;
import script.location;
import script.obj_id;

/** Fixed rosters for the two exterior guard posts. Other city spawners retain their random columns. */
public class frontage_patrol extends script.base_script
{
    private static final String[] NASHAL = {
        "fed_dub_captain", "fed_dub_constable", "fed_dub_patrolman", "fed_dub_constable"
    };
    private static final String[] KOR_VELLA = {
        "crackdown_imperial_colonel_hard", "crackdown_stormtrooper_hard",
        "crackdown_imperial_warrant_officer_ii_hard"
    };
    private static final String MEMBER = "frontageGuard.";
    private static final String OWNER = "cityMobSpawner";
    private static final String DEATH = "city.city_mob_death_msg";

    private String[] roster(obj_id self) throws InterruptedException
    {
        String post = getStringObjVar(self, "frontage");
        String planet = getLocation(self).area;
        if ("talus".equals(planet) && "nashal".equals(post))
        {
            return NASHAL;
        }
        // Match guard_spawner.getGuardArea (including the local police override), not the street ratio.
        if ("corellia".equals(planet) && "kor_vella".equals(post) &&
            utils.getIntScriptVar(self, "police") != 1 &&
            gcw.getImperialPercentileByRegion(self) - gcw.getRebelPercentileByRegion(self) > 2)
        {
            return KOR_VELLA;
        }
        return null;
    }

    private location point(location origin, float dx, float dz) throws InterruptedException
    {
        location p = new location(origin);
        p.x += dx;
        p.z += dz;
        p.y = getHeightAtLocation(p.x, p.z);
        return p;
    }

    private void lead(obj_id npc, location origin, boolean nashal) throws InterruptedException
    {
        if (hasObjVar(npc, "ai.inFormation"))
        {
            removeObjVar(npc, "ai.inFormation");
            removeObjVar(npc, "ai.formationType");
            removeObjVar(npc, "ai.formationPosition");
        }
        if (aiGetMovementState(npc) == MOVEMENT_PATROL)
        {
            return;
        }
        // Use actual world points. The city graphs do not supply patrol1 through patrol6 here.
        float dx = nashal ? 25.0f : -0.10f;
        float dz = nashal ? -9.425f : 8.25f;
        // At Nashal the western turn reaches the grass beyond the paved frontage.
        float returnDz = nashal ? 19.675f : -dz;
        location[] route = { point(origin, dx, dz), point(origin, -dx, returnDz) };
        ai_lib.setPatrolFlipPath(npc, route);
    }

    private void reconcile(obj_id self) throws InterruptedException
    {
        String[] roles = roster(self);
        if (roles == null)
        {
            clearGuards(self);
            return;
        }
        obj_id leader = null;
        int position = 0;
        location home = getLocation(self);
        for (int i = 0; i < roles.length; ++i)
        {
            String key = MEMBER + i;
            obj_id npc = getObjIdObjVar(self, key);
            if (isIdNull(npc))
            {
                npc = create.object(roles[i], point(home, 0, 0));
                if (!isIdValid(npc))
                {
                    continue;
                }
                if (!setObjVar(self, key, npc) || !setObjVar(npc, OWNER, self) ||
                    attachScript(npc, DEATH) != SCRIPT_CONTINUE)
                {
                    destroyObject(npc);
                    removeObjVar(self, key);
                    continue;
                }
                ai_lib.setDefaultCalmBehavior(npc, ai_lib.BEHAVIOR_SENTINEL);
            }
            // Keep a destroyed guard's slot reserved until its cityMobKilled callback and delay.
            if (!isIdValid(npc) || !exists(npc) || !self.equals(getObjIdObjVar(npc, OWNER)) ||
                !isInWorld(npc) || ai_lib.isAiDead(npc))
            {
                continue;
            }
            if (leader == null)
            {
                leader = npc;
                if (!ai_lib.isInCombat(npc))
                {
                    lead(npc, home, roles == NASHAL);
                }
            }
            else
            {
                ++position;
                if (!leader.equals(getObjIdObjVar(npc, "ai.inFormation")) ||
                    getIntObjVar(npc, "ai.formationPosition") != position ||
                    (aiGetMovementState(npc) != MOVEMENT_FOLLOW && !ai_lib.isInCombat(npc)))
                {
                    ai_lib.clearPatrolPath(npc);
                    ai_lib.followInFormation(npc, leader, ai_lib.FORMATION_COLUMN, position);
                }
            }
        }
    }

    private void clearGuards(obj_id self) throws InterruptedException
    {
        for (int i = 0; i < NASHAL.length; ++i)
        {
            String key = MEMBER + i;
            obj_id npc = getObjIdObjVar(self, key);
            if (isIdNull(npc))
            {
                continue;
            }
            if (isIdValid(npc) && exists(npc) && self.equals(getObjIdObjVar(npc, OWNER)))
            {
                detachScript(npc, DEATH);
                if (!destroyObject(npc))
                {
                    attachScript(npc, DEATH);
                    continue;
                }
            }
            removeObjVar(self, key);
        }
    }

    public int OnAttach(obj_id self) throws InterruptedException
    {
        if (!hasMessageTo(self, "maintainFrontage"))
        {
            messageTo(self, "maintainFrontage", null, 3, false);
        }
        return SCRIPT_CONTINUE;
    }

    public int OnInitialize(obj_id self) throws InterruptedException
    {
        // Reclaim prior children on server load, like the normal guard spawner.
        clearGuards(self);
        return OnAttach(self);
    }

    public int maintainFrontage(obj_id self, dictionary params) throws InterruptedException
    {
        if (!hasMessageTo(self, "maintainFrontage"))
        {
            messageTo(self, "maintainFrontage", null, 10, false);
        }
        reconcile(self);
        return SCRIPT_CONTINUE;
    }

    public int cityMobKilled(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id dead = params.getObjId("deadNpc");
        if (isIdNull(dead) || exists(dead))
        {
            return SCRIPT_CONTINUE;
        }
        for (int i = 0; i < NASHAL.length; ++i)
        {
            if (dead.equals(getObjIdObjVar(self, MEMBER + i)))
            {
                dictionary request = new dictionary();
                request.put("slot", i);
                request.put("deadNpc", dead);
                messageTo(self, "guardSpawnerRespawnNpc", request, 10, false);
                break;
            }
        }
        return SCRIPT_CONTINUE;
    }

    public int guardSpawnerRespawnNpc(obj_id self, dictionary params) throws InterruptedException
    {
        int slot = params.getInt("slot");
        obj_id dead = params.getObjId("deadNpc");
        if (slot >= 0 && slot < NASHAL.length && !isIdNull(dead) && !exists(dead) &&
            dead.equals(getObjIdObjVar(self, MEMBER + slot)))
        {
            removeObjVar(self, MEMBER + slot);
            reconcile(self);
        }
        return SCRIPT_CONTINUE;
    }

    public int OnDestroy(obj_id self) throws InterruptedException
    {
        clearGuards(self);
        return SCRIPT_CONTINUE;
    }

    public int OnDetach(obj_id self) throws InterruptedException
    {
        clearGuards(self);
        return SCRIPT_CONTINUE;
    }
}
