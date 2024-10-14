package com.fs.starfarer.api.impl.campaign.rulecmd;

public class HSISAShopComm{
    public enum Type{
        SHIP,WEAPON,RESOURCE
    }
    public String id;
    public String spec;
    public int cost;
    public int num;
    public Type type;
    public HSISAShopComm(String id,String spec,Type type,int cost,int num){
        this.id = id;
        this.spec = spec;
        this.cost = cost;
        this.num = num;
        this.type = type;
    }
}