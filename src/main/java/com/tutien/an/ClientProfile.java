package com.tutien.an;

/** bedrock: quyết định cách render. touch: quyết định bộ phím (Bedrock hoặc /an mode mobile). */
public record ClientProfile(boolean bedrock, boolean touch) {
    public String hints() {
        return touch ? "[Ngồi+Đánh] [Đánhx3] [Ngồi x2] [Ngồi+Chạm]" : "[Q] [L-L-R] [F] [Shift+RC]";
    }
}
