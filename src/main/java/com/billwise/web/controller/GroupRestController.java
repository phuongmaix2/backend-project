package com.billwise.web.controller;

import com.billwise.service.GroupService;
import com.billwise.web.dto.group.GroupResponse;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PathVariable;

import com.billwise.web.dto.group.GroupRequest;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.PutMapping;
import com.billwise.web.dto.group.AddGroupMemberRequest;
import com.billwise.web.dto.group.GroupMemberResponse;

import java.util.List;

@RestController
@RequestMapping("/api/v1/groups")
/**
 * REST endpoints for group management; authorization remains in GroupService.
 */
public class GroupRestController {

    private final GroupService groupService;

    public GroupRestController(GroupService groupService) {
        this.groupService = groupService;
    }

    @GetMapping
    public List<GroupResponse> findGroups(
            Authentication authentication) {

        return groupService.findGroupsForUser(
                authentication.getName());
    }

    @GetMapping("/{groupId}")
    public GroupResponse findGroup(
            @PathVariable Long groupId,
            Authentication authentication) {

        return groupService.findGroupForUser(
                groupId,
                authentication.getName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GroupResponse createGroup(
            @Valid @RequestBody GroupRequest request,
            Authentication authentication) {

        return groupService.createGroup(
                authentication.getName(),
                request);
    }

    @PutMapping("/{groupId}")
    public GroupResponse updateGroup(
            @PathVariable Long groupId,
            @Valid @RequestBody GroupRequest request,
            Authentication authentication) {

        return groupService.updateGroup(
                groupId,
                authentication.getName(),
                request);
    }

    @GetMapping("/{groupId}/members")
    public List<GroupMemberResponse> findMembers(
            @PathVariable Long groupId,
            Authentication authentication) {

        return groupService.findMembers(
                groupId,
                authentication.getName());
    }

    @PostMapping("/{groupId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public GroupMemberResponse addMember(
            @PathVariable Long groupId,
            @Valid @RequestBody AddGroupMemberRequest request,
            Authentication authentication) {

        return groupService.addMember(
                groupId,
                authentication.getName(),
                request);
    }

    @DeleteMapping("/{groupId}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(
            @PathVariable Long groupId,
            @PathVariable Long userId,
            Authentication authentication) {

        groupService.removeMember(
                groupId,
                userId,
                authentication.getName());
    }

    @DeleteMapping("/{groupId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteGroup(
            @PathVariable Long groupId,
            Authentication authentication) {

        groupService.deleteGroup(
                groupId,
                authentication.getName());
    }
}
