package org.example.model.model;

import com.google.gson.annotations.SerializedName;

import java.util.List;

public class DadosClima {
    @SerializedName("name")
    public String nomeCidade;

    @SerializedName("timezone")
    public int timezoneOffset; // Diferença em segundos UTC

    @SerializedName("main")
    public MainData main;

    @SerializedName("wind")
    public WindData wind;

    @SerializedName("weather")
    public List<WeatherCondition> weather;

    @SerializedName("dt")
    public long dataHoraAtualizacaoUnix;
}
