import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
public final class FakeInventory implements Container{
private ItemStack[] items;public int changes;
FakeInventory(int slots){items=new ItemStack[slots];for(int i=0;i<slots;i++)items[i]=ItemStack.EMPTY;}
public int getContainerSize(){return items.length;}
public ItemStack getItem(int i){return items[i];}
public void setItem(int i,ItemStack s){items[i]=s;}
public void setChanged(){changes++;}
}
