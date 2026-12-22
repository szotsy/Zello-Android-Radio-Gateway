package com.videotourzala.zellogateway;

interface IVirtuMicService {
    void destroy() = 16777114;
    boolean start() = 1;
    int writePcm(in short[] samples) = 2;
    void stop() = 3;
    String getStatus() = 4;
}
