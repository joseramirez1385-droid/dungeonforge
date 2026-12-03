var s = dungeonforge.session.GameSession.start("x");
var r = s.getContext().getCurrentRoom();
r.addItem(new dungeonforge.items.Armor("Anvil", 99.0, 5, 1));
int before = r.getFloorItems().size();
s.runLine("take anvil");
System.out.println("floor " + before + " -> " + r.getFloorItems().size() + "   carried " + (s.getPlayer().findItem("anvil") != null));
/exit
