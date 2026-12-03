var w = dungeonforge.session.GameSession.buildWorldOnly("x");
var rs = w.getLevels().get(w.getLevels().size()-1).getRooms();
System.out.println("loot " + w.totalLoot() + "  monsters " + w.totalMonsters() + "  boss-room getChests " + rs.get(rs.size()-1).getChests().size());
/exit
