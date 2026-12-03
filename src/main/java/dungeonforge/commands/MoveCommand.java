package dungeonforge.commands;

import dungeonforge.core.Combat;
import dungeonforge.core.DungeonLevel;
import dungeonforge.core.Room;
import dungeonforge.events.EventType;
import dungeonforge.events.GameEvent;

/** WEEK 7 -- COMMAND. */
public class MoveCommand extends AbstractCommand {

    private final String direction;

    public MoveCommand(GameContext ctx, String direction) {
        super(ctx, direction);
        this.direction = direction.toLowerCase();
    }

    @Override
    protected boolean doExecute() {
        Room next = room().getExit(direction);
        if (next == null) {
            bus().message("There is no way " + direction + ".");
            return false;
        }
        DungeonLevel from = ctx.getWorld().levelContaining(room());
        DungeonLevel to = ctx.getWorld().levelContaining(next);
        ctx.setCurrentRoom(next);

        if (from.getDepth() != to.getDepth()) {
            bus().publish(GameEvent.of(EventType.LEVEL_ENTERED,
                    "depth", to.getDepth(), "theme", to.getThemeName()));
        }

        Combat.restAfterRoom(player());
        bus().publish(GameEvent.message("You go " + direction + "."));
        return true;
    }

    @Override public String getDescription() { return direction; }
}
