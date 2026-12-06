package dungeonforge.commands;

import dungeonforge.items.Item;
import dungeonforge.items.Key;
import dungeonforge.items.LockedChest;

import java.util.Locale;

public class UnlockCommand extends AbstractCommand {

    public UnlockCommand(GameContext ctx, String args) {
        super(ctx, args);
    }

    @Override
    protected boolean doExecute() {
        LockedChest target = null;
        for (Item i : room().getFloorItems()) {
            if (i instanceof LockedChest lc && lc.isLocked() && matches(lc)) {
                target = lc;
                break;
            }
        }
        if (target == null) {
            bus().message("There is nothing locked here.");
            return false;
        }
        for (Item i : player().getInventory()) {
            if (i instanceof Key k && target.unlock(k)) {
                bus().message("The " + k.getName() + " turns. The " + target.getName() + " opens.");
                return true;
            }
        }
        bus().message("You need a key that fits " + target.getName() + ".");
        return false;
    }

    private boolean matches(Item i) {
      return args.isBlank() || i.getName().toLowerCase().contains(args.toLowerCase(Locale.ROOT));
    }

    @Override
    public String getDescription() {
        return ("unlock " + args).trim();
    }
}
