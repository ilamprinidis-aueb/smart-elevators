package ui.model;

public class RideRequest { 

private int fromFloor;
private int toFloor;
private boolean vip;

public RideRequest(int fromFloor, int toFloor, boolean vip) {
    this.fromFloor = fromFloor;
    this.toFloor = toFloor;
    this.vip = vip;
}
public RideRequest() {
}

public int getFromFloor(){
    return fromFloor;
}
public void setFromFloor(int fromFloor) {
    this.fromFloor = fromFloor;
}
public int getToFloor(){
    return toFloor;
}
public void setToFloor(int toFloor) {
    this.toFloor = toFloor;
}
public boolean isVip(){
    return vip;
}
public void setVip(boolean vip) {
    this.vip = vip;
}
}
