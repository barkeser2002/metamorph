package mchorse.metamorph.network.common.survival;

import io.netty.buffer.ByteBuf;
import mchorse.metamorph.api.MorphUtils;
import mchorse.metamorph.api.morphs.AbstractMorph;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

public class PacketMorphPlayer implements IMessage
{
    public int id;
    public AbstractMorph morph;

    /**
     * The same packet is written once per every player who sees the morphed player,
     * serializing the morph every time is expensive
     */
    private byte[] cache;
    private AbstractMorph cached;

    public PacketMorphPlayer()
    {}

    public PacketMorphPlayer(int id, AbstractMorph morph)
    {
        this.id = id;
        this.morph = morph;
    }

    @Override
    public void fromBytes(ByteBuf buf)
    {
        this.id = buf.readInt();
        this.morph = MorphUtils.morphFromBuf(buf);
    }

    @Override
    public void toBytes(ByteBuf buf)
    {
        buf.writeInt(this.id);

        if (this.cache == null || this.cached != this.morph)
        {
            int start = buf.writerIndex();

            MorphUtils.morphToBuf(buf, this.morph);

            this.cache = new byte[buf.writerIndex() - start];
            this.cached = this.morph;
            buf.getBytes(start, this.cache);
        }
        else
        {
            buf.writeBytes(this.cache);
        }
    }
}