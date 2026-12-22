package com.farmabook.farmAbook.identity.service;

import com.farmabook.farmAbook.identity.entity.User;

public interface ProfileCompletionChecker {
    String getRoleType(); // "FARMER", "VENDOR", etc.
    boolean isComplete(User user);
    String getIncompleteAction(); // e.g. "COMPLETE_FARMER_PROFILE" — tells the app what screen to show
}
