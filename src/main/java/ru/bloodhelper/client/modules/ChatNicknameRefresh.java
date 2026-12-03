package ru.bloodhelper.client.modules;

/** Refresh only local chat click styles, without replaying received messages or staff counters. */
public interface ChatNicknameRefresh {
    void bloodhelper$refreshNicknameLinks();
}
