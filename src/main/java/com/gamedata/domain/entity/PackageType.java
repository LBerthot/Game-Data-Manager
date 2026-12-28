package com.gamedata.domain.entity;

public enum PackageType {
    CORE,
    DLC,
    MOD;

    /**
     * Dependency direction follows the layering: a package may only depend on
     * its own tier or below — mods build upon anything, DLCs upon the core and
     * other DLCs but never upon mods, and the core upon nothing.
     */
    public boolean canDependOn(PackageType dependencyType) {
        return this.ordinal() >= dependencyType.ordinal();
    }
}
