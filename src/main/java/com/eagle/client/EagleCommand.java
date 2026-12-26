package com.eagle.client;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.input.Keyboard;

import java.util.List;
import java.util.Locale;

public class EagleCommand extends CommandBase {
    private final EagleConfig config;
    private final EagleController controller;

    public EagleCommand(EagleConfig config, EagleController controller) {
        this.config = config;
        this.controller = controller;
    }

    @Override
    public String getCommandName() {
        return "eagle";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/eagle <toggle|gui|bind|status>";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public boolean canCommandSenderUseCommand(ICommandSender sender) {
        return true;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) throws CommandException {
        String action = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (action.equals("toggle") && args.length == 1) {
            controller.setEnabled(!config.enabled);
            say(sender, "Eagle " + (config.enabled ? "enabled" : "disabled"));
        } else if (action.equals("gui") && args.length == 1) {
            controller.requestSettingsScreen();
        } else if (action.equals("bind") && args.length <= 2) {
            if (args.length == 1) {
                say(sender, "Current toggle key: " + EagleConfig.keyName(config.toggleKeyCode));
            } else {
                bind(sender, args[1].toUpperCase(Locale.ROOT));
            }
        } else if (action.equals("status") && args.length == 1) {
            status(sender);
        } else {
            say(sender, "/eagle toggle");
            say(sender, "/eagle gui");
            say(sender, "/eagle bind <key>");
            say(sender, "/eagle status");
        }
    }

    private void bind(ICommandSender sender, String name) throws CommandException {
        int code = Keyboard.KEY_NONE;
        if (!name.equals("NONE")) {
            code = Keyboard.getKeyIndex(name);
            if (code == Keyboard.KEY_NONE || !EagleConfig.isValidKeyCode(code)) {
                throw new CommandException("Invalid key: " + name);
            }
        }
        if (controller.isSneakKey(code)) {
            throw new CommandException(name + " is your sneak key; pick another");
        }
        controller.setToggleKey(code);
        config.save();
        say(sender, "Toggle key set to " + EagleConfig.keyName(code));
        String conflict = controller.findConflict(code);
        if (conflict != null) {
            say(sender, "Warning: that key is also used by " + conflict);
        }
    }

    private void status(ICommandSender sender) {
        say(sender, "Enabled: " + (config.enabled ? "ON" : "OFF"));
        say(sender, "Toggle key: " + EagleConfig.keyName(config.toggleKeyCode));
        say(sender, String.format(Locale.ROOT, "Edge offset: %.2f - %.2f",
                config.edgeOffsetMin, config.edgeOffsetMax));
        say(sender, "Release delay: " + config.releaseDelayMinTicks + " - "
                + config.releaseDelayMaxTicks + " ticks");
        say(sender, "Minimum hold: " + config.minHoldTicks + " ticks");
        say(sender, "Minimum pitch: " + Math.round(config.minPitch) + " degrees");
    }

    private static void say(ICommandSender sender, String text) {
        sender.addChatMessage(new ChatComponentText(
                EnumChatFormatting.GOLD + "[Eagle] " + EnumChatFormatting.GRAY + text));
    }

    @Override
    public List<String> addTabCompletionOptions(ICommandSender sender, String[] args, BlockPos pos) {
        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(args, "toggle", "gui", "bind", "status");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("bind")) {
            return getListOfStringsMatchingLastWord(args,
                    "R", "G", "V", "F", "LCONTROL", "LSHIFT", "SPACE", "NONE");
        }
        return null;
    }
}
