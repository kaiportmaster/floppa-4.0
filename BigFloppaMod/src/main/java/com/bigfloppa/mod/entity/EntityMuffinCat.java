package com.bigfloppa.mod.entity;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

import com.bigfloppa.mod.FloppaMod;

/** Jefe, o gatito temporal invocado con el Cake Staff. */
public class EntityMuffinCat extends EntityBrain {

    private int life;

    public EntityMuffinCat(World world) {
        super(world);
        setSize(1.8F, 2.0F);
        experienceValue = 100;
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(20, Byte.valueOf((byte) 0));
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        stats(300, 8);
        getEntityAttribute(SharedMonsterAttributes.knockbackResistance).setBaseValue(0.8D);
    }

    public boolean isSummon() {
        return dataWatcher.getWatchableObjectByte(20) == 1;
    }

    @Override
    public boolean isBoss() {
        return !isSummon();
    }

    public void summonFor(EntityPlayer player) {
        dataWatcher.updateObject(20, Byte.valueOf((byte) 1));
        setOwnerPlayer(player);
        life = 20 * 120;
        resize(0.7F, 0.8F);
        stats(30, 4);
        setHealth(30);
        experienceValue = 0;
    }

    public boolean isSummonedBy(EntityPlayer player) {
        return isSummon() && player.getUniqueID().toString().equals(func_152113_b());
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (isSummon()) {
            if (width > 1) resize(0.7F, 0.8F);
            if (!worldObj.isRemote && --life <= 0) setDead();
        }
    }

    @Override
    protected String voice() {
        return "muffin";
    }

    @Override
    protected int useSpecial(EntityLivingBase target) {
        if (isBoss() && rand.nextInt(3) == 0) {
            leapAt(target, 0.8D);
        } else {
            animate(SHOOT);
            int count = isBoss() ? 1 + phase() : 1;
            for (int i = 0; i < count; i++) {
                worldObj.spawnEntityInWorld(new EntityCake(worldObj, this, target, i * 1.5D));
            }
            worldObj.playSoundAtEntity(this, "floppamod:muffin.throw", 1.0F, 1.0F);
        }
        return isBoss() ? 70 - phase() * 20 : 40;
    }

    @Override
    protected void dropFewItems(boolean hitByPlayer, int looting) {
        if (!isSummon()) dropItem(FloppaMod.staff, 1);
    }

    @Override
    public boolean interact(EntityPlayer player) {
        return false;
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setBoolean("summon", isSummon());
        tag.setInteger("life", life);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        dataWatcher.updateObject(20, Byte.valueOf((byte) (tag.getBoolean("summon") ? 1 : 0)));
        life = tag.getInteger("life");
    }
}
