package com.androidsweeper.app.shizuku;

interface ISweeperShellService {
    void destroy() = 16777114;
    int uninstallPackage(String packageName, boolean forCurrentUserOnly) = 1;
    long getPathSizeBytes(String path) = 2;
    int getPathFileCount(String path) = 3;
    boolean pathExists(String path) = 4;
    boolean deletePath(String path) = 5;
    String[] listChildNames(String directoryPath) = 6;
    boolean grantAppOpsPermissions(String packageName) = 7;
    String[] measureSubdirectoriesBytes(String directoryPath) = 8;
    int getShellUid() = 9;
}
