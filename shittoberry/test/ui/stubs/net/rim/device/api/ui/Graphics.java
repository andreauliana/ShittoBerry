package net.rim.device.api.ui;
public class Graphics { public java.awt.Graphics2D g; public Graphics(java.awt.Graphics2D g){this.g=g;}
 public void setColor(int c){g.setColor(new java.awt.Color(c));} public void fillRect(int a,int b,int c,int d){g.fillRect(a,b,c,d);} public void drawRect(int a,int b,int c,int d){g.drawRect(a,b,c,d);} public void drawLine(int a,int b,int c,int d){g.drawLine(a,b,c,d);}
 public int drawText(String s,int x,int y){g.drawString(s,x,y+g.getFontMetrics().getAscent());return 0;} public int drawText(String s,int x,int y,int f,int w){java.awt.Shape c=g.getClip(); g.clipRect(x,y,w,40); drawText(s,x,y); g.setClip(c); return 0;}
 public void setFont(Font f){g.setFont(f.awt);} }
