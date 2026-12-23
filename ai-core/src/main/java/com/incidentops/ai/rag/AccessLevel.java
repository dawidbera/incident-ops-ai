package com.incidentops.ai.rag;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Hierarchical access levels controlling runbook visibility during RAG retrieval.
 */
public enum AccessLevel {
    PUBLIC(0),
    DEV(1),
    SRE(2);

    private final int rank;

    AccessLevel(int rank) {
        this.rank = rank;
    }

    /**
     * Returns all access levels visible to a caller holding this role.
     */
    public Set<AccessLevel> visibleLevels() {
        EnumSet<AccessLevel> visible = EnumSet.noneOf(AccessLevel.class);
        for (AccessLevel candidate : values()) {
            if (candidate.rank <= this.rank) {
                visible.add(candidate);
            }
        }
        return visible;
    }

    /**
     * Returns visible access level names as strings for SQL filtering.
     */
    public List<String> visibleLevelNames() {
        return visibleLevels().stream().map(Enum::name).toList();
    }
}
