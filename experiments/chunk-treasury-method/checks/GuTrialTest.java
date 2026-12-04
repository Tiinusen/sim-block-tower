package com.simblocktower.a0;
public final class GuTrialTest {
  public static void main(String[] args){
    GuTrial a=new GuTrial(),c=new GuTrial(),p=new GuTrial();
    for(int i=1;i<=80;i++){boolean ready=i==20;a.advance(ready);c.advance(ready);p.advance(false);}
    if(!a.digest().equals(c.digest())||a.commission()!=20||a.revenue()!=3||p.revenue()!=0)throw new AssertionError();
    System.out.println("PURE_REDUCER_PASS: A and certified C="+a.digest()+"; pending P="+p.digest()+". NO_MINECRAFT_PROOF");
  }
}
