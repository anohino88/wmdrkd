package io.github.augmentwild.domain;

import java.util.*;

/** Private, bounded match journal. Display text and immutable evidence travel together. */
public final class CombatHistory {
    private static final int CAPACITY = 30;
    private record Row(CombatEvent event,String text,boolean damage) {}
    private static final java.time.format.DateTimeFormatter UTC = java.time.format.DateTimeFormatter
            .ofPattern("HH:mm:ss").withZone(java.time.ZoneOffset.UTC);
    private final Map<UUID,Deque<Row>> rows = new HashMap<>();
    private final Set<Object> observed = Collections.newSetFromMap(new WeakHashMap<>());

    public boolean beginObservation(Object event) { return observed.add(event); }

    public void record(UUID id, String row) {
        record(id,null,row);
    }

    public void record(UUID id,CombatEvent event,String text) {
        record(id,event,text,false);
    }

    public void recordDamage(UUID id,CombatEvent event,String text) {
        record(id,event,text,true);
    }

    private void record(UUID id,CombatEvent event,String text,boolean damage) {
        var recent = rows.computeIfAbsent(id, unused -> new ArrayDeque<>());
        if (recent.size() == CAPACITY) recent.removeLast();
        recent.addFirst(new Row(event,text,damage));
    }

    public List<String> recent(UUID id) {
        return rows.containsKey(id) ? rows.get(id).stream().map(CombatHistory::format).toList() : List.of();
    }

    private static String format(Row row) {
        var e = row.event;
        if (e == null) return row.text;
        var prefix = UTC.format(e.occurred()) + "  " + row.text;
        if (!row.damage) return prefix;
        return prefix + String.format(Locale.ROOT," · 체력 %.1f · 흡수 %.1f · 보호막 %.1f",e.hp(),e.absorption(),e.shield())
                + (e.cancelled() ? " · 취소" : e.unclassified() ? " · UNCLASSIFIED" : "");
    }

    public List<CombatEvent> events(UUID id) {
        var recent = rows.get(id);
        return recent == null ? List.of() : recent.stream().map(Row::event).filter(Objects::nonNull).toList();
    }

    public void clear() {
        rows.clear();
        observed.clear();
    }
}
