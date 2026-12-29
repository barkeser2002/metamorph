package mchorse.metamorph.api.creative.sections;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mchorse.mclib.utils.JsonUtils;
import mchorse.metamorph.Metamorph;
import mchorse.metamorph.api.MorphManager;
import mchorse.metamorph.api.creative.categories.AcquiredCategory;
import mchorse.metamorph.api.creative.categories.MorphCategory;
import mchorse.metamorph.api.creative.categories.RecentCategory;
import mchorse.metamorph.api.creative.categories.UserCategory;
import mchorse.metamorph.api.morphs.AbstractMorph;
import mchorse.metamorph.capabilities.morphing.IMorphing;
import mchorse.metamorph.capabilities.morphing.Morphing;
import mchorse.metamorph.client.gui.creative.GuiCreativeMorphsList;
import mchorse.metamorph.client.gui.creative.GuiMorphSection;
import mchorse.metamorph.client.gui.creative.GuiUserSection;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.commons.io.FileUtils;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * User morph section
 *
 * Here we store acquired morphs, recently edited morphs and custom
 * categories created by the player
 */
public class UserSection extends MorphSection
{
    public AcquiredCategory acquired;
    public RecentCategory recent;

    public boolean loaded = false;
    public List<UserCategory> global = new ArrayList<UserCategory>();

    /**
     * What couldn't be read from the file (i.e. blacklisted by the server, or a mod isn't
     * installed). It's written back as is, otherwise the next save would delete it for good
     */
    private final Map<UserCategory, List<JsonElement>> unreadMorphs = new IdentityHashMap<UserCategory, List<JsonElement>>();
    private final List<JsonElement> unreadCategories = new ArrayList<JsonElement>();

    public UserSection(String title)
    {
        super(title);

        this.acquired = new AcquiredCategory(this, "acquired");
        this.recent = new RecentCategory(this, "recent");
    }

    @Override
    public void add(MorphCategory category)
    {
        super.add(category);

        if (category instanceof UserCategory)
        {
            this.global.add((UserCategory) category);
        }

        this.save();
    }

    @Override
    public void remove(MorphCategory category)
    {
        super.remove(category);

        if (category instanceof UserCategory)
        {
            this.global.remove(category);
        }

        this.save();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void update(World world)
    {
        super.update(world);

        IMorphing morphing = Morphing.get(Minecraft.getMinecraft().player);

        this.categories.clear();
        this.categories.add(this.acquired);
        this.categories.add(this.recent);
        this.acquired.setMorphs(morphing == null ? Collections.emptyList() : morphing.getAcquiredMorphs());

        if (!this.loaded)
        {
            this.load();
            this.loaded = true;
        }

        this.categories.addAll(this.global);
    }

    /**
     * The categories get filled when a morph menu is opened, and emptied when the player
     * leaves the server. Without this, keybinds wouldn't work after joining until the
     * menu is opened. Acquired morphs also move to another list when the player entity
     * is recreated (death, other dimension)
     */
    @Override
    public boolean keyTyped(EntityPlayer player, int keycode)
    {
        IMorphing morphing = Morphing.get(player);

        if (!this.loaded || (morphing != null && this.acquired.getMorphs() != morphing.getAcquiredMorphs()))
        {
            this.update(player.world);
        }

        return super.keyTyped(player, keycode);
    }

    @Override
    public void reset()
    {
        super.reset();

        if (this.loaded)
        {
            this.save();
            this.loaded = false;
        }

        this.categories.clear();
        this.acquired.setMorphs(Collections.emptyList());
        this.recent.clear();
        this.global.clear();
        this.unreadMorphs.clear();
        this.unreadCategories.clear();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public GuiMorphSection getGUI(Minecraft mc, GuiCreativeMorphsList parent, Consumer<GuiMorphSection> callback)
    {
        return new GuiUserSection(mc, parent, this, callback);
    }

    public void load()
    {
        File file = Metamorph.proxy.list;

        if (!file.exists())
        {
            return;
        }

        this.unreadMorphs.clear();
        this.unreadCategories.clear();

        try
        {
            List<UserCategory> categories = new ArrayList<UserCategory>();
            String content = FileUtils.readFileToString(file, StandardCharsets.UTF_8);
            JsonArray object = new JsonParser().parse(content).getAsJsonArray();
            int i = 0;

            for (JsonElement entry : object)
            {
                UserCategory category = this.loadCategory(entry);

                if (category == null)
                {
                    this.unreadCategories.add(entry);
                }
                else
                {
                    categories.add(category);
                    i += category.getMorphs().size();
                }
            }

            System.out.println("Loading " + categories.size() + " categories with " + i + " morphs!");

            this.global = categories;
        }
        catch (Exception e)
        {
            e.printStackTrace();
            this.backup(file);
        }
    }

    private UserCategory loadCategory(JsonElement entry)
    {
        if (!entry.isJsonObject() || !entry.getAsJsonObject().has("title"))
        {
            return null;
        }

        JsonObject cat = entry.getAsJsonObject();
        UserCategory category = new UserCategory(this, cat.get("title").getAsString());

        if (cat.has("hidden") && cat.get("hidden").isJsonPrimitive())
        {
            category.hidden = cat.get("hidden").getAsBoolean();
        }

        if (!cat.has("morphs"))
        {
            return category;
        }

        List<JsonElement> unread = new ArrayList<JsonElement>();

        for (JsonElement element : cat.get("morphs").getAsJsonArray())
        {
            AbstractMorph morph = null;

            try
            {
                morph = MorphManager.INSTANCE.morphFromNBT(JsonToNBT.getTagFromJson(element.getAsString()));
            }
            catch (Exception e)
            {
                e.printStackTrace();
            }

            /* Some of the morphs change their name when they are read */
            if (morph == null || MorphManager.isBlacklisted(morph.name))
            {
                unread.add(element);
            }
            else
            {
                category.add(morph);
            }
        }

        if (!unread.isEmpty())
        {
            this.unreadMorphs.put(category, unread);
        }

        return category;
    }

    /**
     * The next save replaces the file which couldn't be read, so keep a copy of it
     */
    private void backup(File file)
    {
        try
        {
            FileUtils.copyFile(file, new File(file.getParentFile(), "list.broken-" + System.currentTimeMillis() + ".json"));
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    public void save()
    {
        if (!this.loaded)
        {
            return;
        }

        JsonArray array = new JsonArray();
        int i = 0;

        for (UserCategory category : this.global)
        {
            JsonObject cat = new JsonObject();
            JsonArray morphs = new JsonArray();

            cat.addProperty("title", category.getTitle());
            cat.addProperty("hidden", category.hidden);
            cat.add("morphs", morphs);

            for (AbstractMorph morph : category.getMorphs())
            {
                if (morph != null)
                {
                    morphs.add(morph.toNBT().toString());

                    i ++;
                }
            }

            for (JsonElement unread : this.unreadMorphs.getOrDefault(category, Collections.emptyList()))
            {
                morphs.add(unread);
            }

            array.add(cat);
        }

        for (JsonElement unread : this.unreadCategories)
        {
            array.add(unread);
        }

        System.out.println("Saving " + array.size() + " categories with " + i + " morphs to list.json!");

        try
        {
            /* The game might get closed in the middle of writing, the old file has to survive that */
            File file = Metamorph.proxy.list;
            File temp = new File(file.getParentFile(), file.getName() + ".tmp");

            FileUtils.writeStringToFile(temp, JsonUtils.jsonToPretty(array), StandardCharsets.UTF_8);
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }
}
