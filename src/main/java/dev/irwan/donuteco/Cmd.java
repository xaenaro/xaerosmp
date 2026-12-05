package dev.irwan.donuteco;

import org.bukkit.command.CommandSender;

import java.util.List;

public interface Cmd {
    void run(String name, CommandSender s, String[] a);

    List<String> complete(String name, String[] a);
}
