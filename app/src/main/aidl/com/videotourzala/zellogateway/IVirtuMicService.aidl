package com.videotourzala.zellogateway;

interface IVirtuMicService {
    boolean start();
    int writePcm(in short[] samples);
    void stop();
    String getStatus();
}
