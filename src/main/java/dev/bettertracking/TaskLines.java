package dev.bettertracking;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.FluidStack;

import betterquesting.api.questing.tasks.ITask;
import betterquesting.api.utils.BigItemStack;
import bq_standard.NbtBlockType;
import bq_standard.XPHelper;
import bq_standard.tasks.TaskBlockBreak;
import bq_standard.tasks.TaskCrafting;
import bq_standard.tasks.TaskFluid;
import bq_standard.tasks.TaskHunt;
import bq_standard.tasks.TaskInteractEntity;
import bq_standard.tasks.TaskInteractItem;
import bq_standard.tasks.TaskLocation;
import bq_standard.tasks.TaskMeeting;
import bq_standard.tasks.TaskRetrieval;
import bq_standard.tasks.TaskScoreboard;
import bq_standard.tasks.TaskXP;

final class TaskLines {

    static List<String> describe(ITask task, UUID player) {
        List<String> lines = new ArrayList<>();
        if (task instanceof TaskRetrieval) {
            TaskRetrieval t = (TaskRetrieval) task;
            if (t.requireOnlyOneItem) lines.add("One of:");
            items(lines, t.requiredItems, t.getUsersProgress(player), "");
        } else if (task instanceof TaskCrafting) {
            TaskCrafting t = (TaskCrafting) task;
            items(lines, t.requiredItems, t.getUsersProgress(player), "Craft: ");
        } else if (task instanceof TaskFluid) {
            TaskFluid t = (TaskFluid) task;
            int[] values = t.getUsersProgress(player);
            for (int i = 0; i < t.requiredFluids.size(); i++) {
                FluidStack fluid = t.requiredFluids.get(i);
                if (fluid != null)
                    lines.add(fluid.getLocalizedName() + " - " + value(values, i) + "/" + fluid.amount + " mB");
            }
        } else if (task instanceof TaskHunt) {
            TaskHunt t = (TaskHunt) task;
            lines.add("Hunt: " + entity(t.idName) + " - " + t.getUsersProgress(player) + "/" + t.required);
        } else if (task instanceof TaskInteractEntity) {
            TaskInteractEntity t = (TaskInteractEntity) task;
            lines.add("Interact: " + entity(t.entityID) + " - " + t.getUsersProgress(player) + "/" + t.required);
        } else if (task instanceof TaskInteractItem) {
            TaskInteractItem t = (TaskInteractItem) task;
            lines.add("Interact: " + item(t.targetItem) + " - " + t.getUsersProgress(player) + "/" + t.required);
        } else if (task instanceof TaskBlockBreak) {
            TaskBlockBreak t = (TaskBlockBreak) task;
            int[] values = t.getUsersProgress(player);
            for (int i = 0; i < t.blockTypes.size(); i++) {
                NbtBlockType b = t.blockTypes.get(i);
                if (b != null) lines.add("Break: " + item(b.getItemStack()) + " - " + value(values, i) + "/" + b.n);
            }
        } else if (task instanceof TaskXP) {
            TaskXP t = (TaskXP) task;
            long progress = t.getUsersProgress(player);
            if (t.levels) progress = XPHelper.getXPLevel(progress);
            lines.add((t.levels ? "Levels: " : "XP: ") + progress + "/" + t.amount);
        } else if (task instanceof TaskLocation) {
            TaskLocation t = (TaskLocation) task;
            lines.add((t.hideInfo || t.name == null || t.name.isEmpty() ? label(task) : t.name) + status(task, player));
        } else if (task instanceof TaskMeeting) {
            TaskMeeting t = (TaskMeeting) task;
            lines.add("Meet: " + entity(t.idName) + status(task, player));
        } else if (task instanceof TaskScoreboard) {
            TaskScoreboard t = (TaskScoreboard) task;
            lines
                .add((t.scoreDisp == null || t.scoreDisp.isEmpty() ? label(task) : t.scoreDisp) + status(task, player));
        } else {
            lines.add(label(task) + status(task, player));
        }
        if (lines.isEmpty()) lines.add(label(task) + status(task, player));
        return lines;
    }

    private static String status(ITask task, UUID player) {
        return task.isComplete(player) ? " [done]" : " [incomplete]";
    }

    private static int value(int[] values, int index) {
        return values != null && index < values.length ? values[index] : 0;
    }

    private static void items(List<String> lines, List<BigItemStack> items, int[] progress, String prefix) {
        for (int i = 0; i < items.size(); i++) {
            BigItemStack stack = items.get(i);
            if (stack != null) lines.add(prefix + item(stack) + " - " + value(progress, i) + "/" + stack.stackSize);
        }
    }

    private static String item(BigItemStack big) {
        if (big == null) return "Item";
        ItemStack stack = big.getBaseStack();
        if (stack != null) return stack.getDisplayName();
        return big.hasOreDict() ? big.getOreDict() : "Item";
    }

    private static String label(ITask task) {
        String key = task.getUnlocalisedName();
        if (key == null || key.isEmpty()) return "Task";
        String name = StatCollector.translateToLocal(key);
        return name.equals(key) ? "Task (" + task.getFactoryID() + ")" : name;
    }

    private static String entity(String id) {
        if (id == null || id.isEmpty()) return "entity";
        String key = "entity." + id + ".name";
        String translated = StatCollector.translateToLocal(key);
        return translated.equals(key) ? id : translated;
    }
}
