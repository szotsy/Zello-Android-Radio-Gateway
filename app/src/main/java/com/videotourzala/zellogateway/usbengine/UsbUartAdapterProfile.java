package com.videotourzala.zellogateway.usbengine;

/** Immutable USB-UART adapter identity and line-capability description. */
public final class UsbUartAdapterProfile {
    private final String id;
    private final String displayName;
    private final int vendorId;
    private final int productId;
    private final boolean rtsOutput;
    private final boolean ctsInput;

    public UsbUartAdapterProfile(String id, String displayName, int vendorId, int productId,
                                 boolean rtsOutput, boolean ctsInput) {
        if (id == null || id.trim().isEmpty()) throw new IllegalArgumentException("id is required");
        if (displayName == null || displayName.trim().isEmpty()) throw new IllegalArgumentException("displayName is required");
        this.id = id;
        this.displayName = displayName;
        this.vendorId = vendorId;
        this.productId = productId;
        this.rtsOutput = rtsOutput;
        this.ctsInput = ctsInput;
    }

    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public int getVendorId() { return vendorId; }
    public int getProductId() { return productId; }
    public boolean hasRtsOutput() { return rtsOutput; }
    public boolean hasCtsInput() { return ctsInput; }
    public boolean matches(int vid, int pid) { return vendorId == vid && productId == pid; }
}
