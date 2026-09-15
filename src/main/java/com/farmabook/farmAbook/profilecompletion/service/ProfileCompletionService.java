package com.farmabook.farmAbook.profilecompletion.service;

import com.farmabook.farmAbook.profilecompletion.dto.RoleProfileStatusDTO;
import com.farmabook.farmAbook.entity.User;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class ProfileCompletionService {

    // Spring auto-injects every ProfileCompletionChecker bean into this list
    @Autowired
    private List<ProfileCompletionChecker> checkers;

    public List<RoleProfileStatusDTO> getStatusForUser(User user) {
        var userRoles = user.getRoleNames();

        return checkers.stream()
                .filter(checker -> userRoles.contains(checker.getRoleType()))
                .map(checker -> new RoleProfileStatusDTO(
                        checker.getRoleType(),
                        checker.isComplete(user),
                        checker.isComplete(user) ? null : checker.getIncompleteAction()
                ))
                .collect(Collectors.toList());
    }
}
