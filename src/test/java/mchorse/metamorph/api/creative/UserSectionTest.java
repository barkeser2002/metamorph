package mchorse.metamorph.api.creative;

import mchorse.metamorph.CommonProxy;
import mchorse.metamorph.Metamorph;
import mchorse.metamorph.api.IMorphFactory;
import mchorse.metamorph.api.MorphManager;
import mchorse.metamorph.api.creative.sections.UserSection;
import mchorse.metamorph.api.morphs.AbstractMorph;
import mchorse.metamorph.client.gui.editor.GuiAbstractMorph;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import org.apache.commons.io.FileUtils;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * The player's own morphs (list.json) have to survive leaving the server and joining it again
 */
public class UserSectionTest
{
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private File list;
    private final Factory factory = new Factory();
    private CommonProxy previous;

    @Before
    public void setUp()
    {
        this.previous = Metamorph.proxy;
        this.list = new File(this.folder.getRoot(), "list.json");

        Metamorph.proxy = new CommonProxy();
        Metamorph.proxy.list = this.list;
        MorphManager.INSTANCE.factories.add(this.factory);
    }

    @After
    public void tearDown()
    {
        Metamorph.proxy = this.previous;
        MorphManager.INSTANCE.factories.remove(this.factory);
        MorphManager.INSTANCE.activeBlacklist.clear();
    }

    @Test
    public void keybindSurvivesRejoin() throws Exception
    {
        this.write("[{\"title\":\"a\",\"hidden\":false,\"morphs\":[\"{Name:\\\"test\\\",Keybind:35}\"]}]");

        UserSection section = this.rejoin(this.rejoin(new UserSection("user")));

        assertEquals(35, section.global.get(0).getMorphs().get(0).keybind);
    }

    @Test
    public void unreadableMorphsAreNotDeleted() throws Exception
    {
        this.write("[{\"title\":\"a\",\"hidden\":false,\"morphs\":[\"{Name:\\\"missing\\\",Keybind:36}\",\"{Name:\\\"test\\\"}\",\"{broken\"]}]");
        this.rejoin(new UserSection("user"));

        String content = this.read();

        assertTrue(content, content.contains("missing") && content.contains("Keybind:36") && content.contains("{broken") && content.contains("test"));
    }

    @Test
    public void blacklistedMorphsAreNotDeleted() throws Exception
    {
        this.write("[{\"title\":\"a\",\"hidden\":false,\"morphs\":[\"{Name:\\\"test\\\",Keybind:37}\"]}]");
        MorphManager.INSTANCE.activeBlacklist.add("test");

        UserSection section = this.rejoin(new UserSection("user"));

        assertTrue(section.global.get(0).getMorphs().isEmpty());
        assertTrue(this.read().contains("Keybind:37"));

        MorphManager.INSTANCE.activeBlacklist.clear();
        section.load();

        assertEquals(37, section.global.get(0).getMorphs().get(0).keybind);
    }

    @Test
    public void brokenFileIsKept() throws Exception
    {
        this.write("[{\"title\":\"a\",\"morphs\":[\"{Name:");
        this.rejoin(new UserSection("user"));

        File[] copies = this.folder.getRoot().listFiles((dir, name) -> name.startsWith("list.broken-"));

        assertEquals(1, copies.length);
        assertTrue(FileUtils.readFileToString(copies[0], StandardCharsets.UTF_8).contains("{Name:"));
        assertFalse(new File(this.folder.getRoot(), "list.json.tmp").exists());
    }

    /** Join (what {@link UserSection#update} does), leave the server, join again */
    private UserSection rejoin(UserSection section)
    {
        section.load();
        section.loaded = true;
        section.reset();

        UserSection joined = new UserSection("user");

        joined.load();
        joined.loaded = true;

        return joined;
    }

    private void write(String json) throws Exception
    {
        FileUtils.writeStringToFile(this.list, json, StandardCharsets.UTF_8);
    }

    private String read() throws Exception
    {
        return FileUtils.readFileToString(this.list, StandardCharsets.UTF_8);
    }

    private static class Factory implements IMorphFactory
    {
        @Override
        public void register(MorphManager manager)
        {}

        @Override
        public void registerMorphEditors(Minecraft mc, List<GuiAbstractMorph> editors)
        {}

        @Override
        public boolean hasMorph(String name)
        {
            return name.equals("test");
        }

        @Override
        public AbstractMorph getMorphFromNBT(NBTTagCompound tag)
        {
            TestMorph morph = new TestMorph();

            morph.fromNBT(tag);

            return morph;
        }
    }

    private static class TestMorph extends AbstractMorph
    {
        @Override
        public void renderOnScreen(EntityPlayer player, int x, int y, float scale, float alpha)
        {}

        @Override
        public void render(EntityLivingBase entity, double x, double y, double z, float yaw, float partialTicks)
        {}

        @Override
        public AbstractMorph create()
        {
            return new TestMorph();
        }

        @Override
        public float getWidth(EntityLivingBase target)
        {
            return 1;
        }

        @Override
        public float getHeight(EntityLivingBase target)
        {
            return 1;
        }
    }
}
