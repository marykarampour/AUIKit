package com.prometheussoftware.auikit.uiview.protocols;

import com.prometheussoftware.auikit.classes.UITargetDelegate;

public interface UIControlProtocol {
    void addTarget(Object ID, UITargetDelegate target);
    default boolean isMultiTargetEnabled() { return false; }
    default void setMultiTargetEnabled(boolean multiTargetEnabled) {}
}
