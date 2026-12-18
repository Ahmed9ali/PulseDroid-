package com.example.engine;

interface IShizukuShellService {
    void destroy() = 16777114;
    String[] execArgs(in String[] command, long timeoutMs) = 1;
}
