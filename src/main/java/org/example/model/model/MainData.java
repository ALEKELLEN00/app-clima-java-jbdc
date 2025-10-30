package org.example.model.model;

import com.google.gson.annotations.SerializedName;

public class MainData {
    @SerializedName("temp")
    public double temperatura;

    @SerializedName("humidity")
    public int umidade;
}