package script.corpse;

import script.dictionary;
import script.library.*;
import script.obj_id;
import script.prose_package;
import script.string_id;

public class ai_corpse_inventory extends script.base_script
{
    public ai_corpse_inventory()
    {
    }
    public int OnAboutToReceiveItem(obj_id self, obj_id srcContainer, obj_id transferer, obj_id item) throws InterruptedException
    {
        if (isPlayer(transferer))
        {
            sendSystemMessage(transferer, corpse.SID_REMOVE_ONLY_CORPSE);
            return SCRIPT_OVERRIDE;
        }
        return SCRIPT_CONTINUE;
    }
    public int OnAboutToLoseItem(obj_id self, obj_id destContainer, obj_id transferer, obj_id item) throws InterruptedException
    {
        boolean fragmentWinner = utils.hasScriptVar(item, loot.MUSTAFAR_FRAGMENT_WINNER);
        if (fragmentWinner || utils.hasScriptVar(item, loot.RESERVED_CHEST_PLAYER))
        {
            obj_id recipient = utils.getObjIdScriptVar(item, fragmentWinner ? loot.MUSTAFAR_FRAGMENT_WINNER : loot.RESERVED_CHEST_PLAYER);
            // Server transfers may have no actor. Always check the destination,
            // including bags, and the original player for direct transfers.
            if (isIdValid(recipient) && (isIdNull(transferer) || recipient.equals(transferer))
                    && corpse.hasLootPermissions(getContainedBy(self), recipient))
            {
                obj_id inventory = utils.getInventoryContainer(recipient);
                if (isIdValid(inventory) && (inventory.equals(destContainer) || utils.isNestedWithin(destContainer, inventory)))
                {
                    return SCRIPT_CONTINUE;
                }
            }
            if (isIdValid(transferer) && isPlayer(transferer))
            {
                sendSystemMessage(transferer, new string_id(group.GROUP_STF, "no_loot_permission"));
            }
            return SCRIPT_OVERRIDE;
        }
        boolean pending = hasObjVar(item, loot.PENDING_MUSTAFAR_FRAGMENT);
        if (pending && (!isIdValid(transferer) || !isPlayer(transferer)
                || !isIdValid(destContainer) || hasObjVar(item, "pickupable")
                || !transferer.equals(utils.getContainingPlayer(destContainer))))
        {
            return SCRIPT_OVERRIDE;
        }
        obj_id lootingPlayer = transferer;
        if (!isIdValid(lootingPlayer) || !isPlayer(lootingPlayer))
        {
            lootingPlayer = getContainedBy(destContainer);
        }
        if (isPlayer(lootingPlayer))
        {
            obj_id corpseId = getContainedBy(self);
            if (corpseId == null)
            {
                return pending ? SCRIPT_OVERRIDE : SCRIPT_CONTINUE;
            }
            if (hasObjVar(item, "pickupable"))
            {
                obj_id winningPlayer = getObjIdObjVar(item, "pickupable");
                if (winningPlayer == lootingPlayer)
                {
                    removeObjVar(item, "unpickable");
                    return SCRIPT_CONTINUE;
                }
                string_id noLoot = new string_id(group.GROUP_STF, "no_loot_permission");
                sendSystemMessage(lootingPlayer, noLoot);
                return SCRIPT_OVERRIDE;
            }
            if (corpse.hasLootPermissions(corpseId, lootingPlayer))
            {
                if (loot.isCashLootItem(item))
                {
                    int cash = getIntObjVar(item, "loot.cashAmount");
                    dictionary data = new dictionary();
                    data.put(corpse.DICT_COINS, cash);
                    data.put(corpse.DICT_CORPSE_ID, corpseId);
                    messageTo(lootingPlayer, "handleRequestCoinLoot", data, 0, false);
                    destroyObject(item);
                    return SCRIPT_OVERRIDE;
                }
                if (group.isGrouped(lootingPlayer))
                {
                    obj_id team = getGroupObject(lootingPlayer);
                    int lootRule = getGroupLootRule(team);
                    if (lootRule == 3)
                    {
                        lootingPlayer = loot.chooseRandomLootPlayerFromGroup(self, lootingPlayer);
                    }
                    else if (lootRule == 1)
                    {
                        if (!loot.isMasterLooter(lootingPlayer, true))
                        {
                            return SCRIPT_OVERRIDE;
                        }
                    }
                    if (loot.doGroupLooting(corpseId, lootingPlayer, item))
                    {
                        if (pending && lootRule == group.LOTTERY)
                        {
                            // Only the lottery pulse may settle this selection.
                            return SCRIPT_OVERRIDE;
                        }
                        if (!pending && canPutIn(item, utils.getInventoryContainer(lootingPlayer)) != 0)
                        {
                            loot.sendGroupLootSystemMessage(item, lootingPlayer, group.GROUP_STF, "full_inventory");
                            return SCRIPT_OVERRIDE;
                        }
                    }
                    else 
                    {
                        return SCRIPT_OVERRIDE;
                    }
                }
                if (pending)
                {
                    // Manual pickup reaches here only after the normal group rule.
                    obj_id part = loot.resolveMustafarFragment(item, lootingPlayer);
                    if (isIdValid(part))
                    {
                        obj_id destination = lootingPlayer.equals(transferer) ? destContainer : utils.getInventoryContainer(lootingPlayer);
                        if (putIn(part, destination, lootingPlayer))
                        {
                            group.notifyItemLoot(getGroupObject(lootingPlayer), lootingPlayer, corpseId, part);
                        }
                    }
                    return SCRIPT_OVERRIDE;
                }
                CustomerServiceLog("Loot", "(" + lootingPlayer + ") " + getName(lootingPlayer) + " is attempting to remove (" + item + ") " + getName(item) + " from (" + self + ")" + getName(self) + " to " + destContainer);
            }
            else 
            {
                sendSystemMessage(lootingPlayer, permissions.SID_INSUFFICIENT_PERMISSIONS);
                return SCRIPT_OVERRIDE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int OnLostItem(obj_id self, obj_id destContainer, obj_id transferer, obj_id item) throws InterruptedException
    {
        if (isIdValid(item) && utils.hasScriptVar(item, loot.MUSTAFAR_FRAGMENT_WINNER))
        {
            utils.removeScriptVar(item, loot.MUSTAFAR_FRAGMENT_WINNER);
            if (hasObjVar(item, "pickupable"))
            {
                removeObjVar(item, "pickupable");
            }
        }
        if (isIdValid(item) && utils.hasScriptVar(item, loot.RESERVED_CHEST_PLAYER))
        {
            transferer = utils.getObjIdScriptVar(item, loot.RESERVED_CHEST_PLAYER);
            utils.removeScriptVar(item, loot.RESERVED_CHEST_PLAYER);
        }
        if (!isIdValid(transferer))
        {
            return SCRIPT_CONTINUE;
        }
        if (isPlayer(transferer))
        {
            CustomerServiceLog("Loot", "(" + transferer + ") " + getName(transferer) + " has transferred (" + item + ") " + getName(item) + " from (" + self + ")" + getName(self) + " to " + destContainer);
            obj_id gid = getGroupObject(transferer);
            if (isIdValid(gid))
            {
                group.notifyItemLoot(gid, transferer, getContainedBy(self), item);
                return SCRIPT_CONTINUE;
            }
            prose_package pp = new prose_package();
            string_id lootMsg = new string_id("loot_n", "solo_looted");
            pp = prose.setStringId(pp, lootMsg);
            pp = prose.setTO(pp, item);
            sendSystemMessageProse(transferer, pp);
        }
        obj_id[] itemsLeft = getContents(self);
        if ((itemsLeft == null) || (itemsLeft.length == 0))
        {
            obj_id corpseId = getContainedBy(self);
            if (isIdValid(corpseId))
            {
                corpse.clearLootMeParticle(corpseId);
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int OnOpenedContainer(obj_id self, obj_id whoOpenedMe) throws InterruptedException
    {
        obj_id corpseId = getContainedBy(self);
        if (corpseId == null)
        {
            return SCRIPT_OVERRIDE;
        }
        if (corpse.hasLootPermissions(corpseId, whoOpenedMe))
        {
            corpse.openAICorpse(whoOpenedMe, corpseId);
            int cnt = utils.getIntScriptVar(self, "openCount");
            cnt++;
            utils.setScriptVar(self, "openCount", cnt);
            utils.setScriptVar(corpseId, "lootTimestamp", getGameTime());
            return SCRIPT_CONTINUE;
        }
        return SCRIPT_OVERRIDE;
    }
    public int OnClosedContainer(obj_id self, obj_id whoClosedMe) throws InterruptedException
    {
        int cnt = utils.getIntScriptVar(self, "openCount");
        cnt--;
        if (cnt > 0)
        {
            utils.setScriptVar(self, "openCount", cnt);
            return SCRIPT_CONTINUE;
        }
        obj_id[] itemsLeft = getContents(self);
        if ((itemsLeft == null) || (itemsLeft.length == 0))
        {
            obj_id corpseId = getContainedBy(self);
            if (corpseId == null)
            {
                return SCRIPT_CONTINUE;
            }
            if (!hasObjVar(self, corpse.VAR_HAS_RESOURCE))
            {
                messageTo(corpseId, corpse.HANDLER_CORPSE_EMPTY, null, 0, true);
            }
        }
        return SCRIPT_CONTINUE;
    }
}
