package mchorse.metamorph.network.server.creative;

import mchorse.metamorph.Metamorph;
import mchorse.mclib.network.ServerMessageHandler;
import mchorse.metamorph.capabilities.morphing.IMorphing;
import mchorse.metamorph.capabilities.morphing.Morphing;
import mchorse.metamorph.network.common.creative.PacketSyncMorph;
import net.minecraft.entity.player.EntityPlayerMP;

public class ServerHandlerSyncMorph extends ServerMessageHandler<PacketSyncMorph>
{
    @Override
    public void run(EntityPlayerMP player, PacketSyncMorph message)
    {
        IMorphing cap = Morphing.get(player);

        /* It replaces an acquired morph with any other morph, so the same permission is
         * needed as for the menu which sends this packet */
        if (cap == null || message.morph == null || !Metamorph.proxy.canUse(player))
        {
            return;
        }

        if (message.index >= 0 && message.index < cap.getAcquiredMorphs().size())
        {
            cap.getAcquiredMorphs().set(message.index, message.morph);
        }
    }
}