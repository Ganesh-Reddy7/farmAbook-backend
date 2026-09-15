package com.farmabook.farmAbook.profilecompletion.service;

import com.farmabook.farmAbook.entity.User;

public interface ProfileCompletionChecker {
    String getRoleType(); // "FARMER", "VENDOR", etc.
    boolean isComplete(User user);
    String getIncompleteAction(); // e.g. "COMPLETE_FARMER_PROFILE" — tells the app what screen to show
}
