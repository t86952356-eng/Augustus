package net.augustus.clickgui.newgui;

import java.util.ArrayList;
import java.util.List;
import net.augustus.font.CustomFontUtil;
import net.augustus.settings.Setting;
import net.augustus.settings.SettingGroup;

/**
 * Sub-group of settings inside a module. Rise has no groups (its settings are
 * flat), so the group header reuses the Rise single choice row style (16px
 * label, ":" suffix) and the children are indented by 10px, matching the
 * indent Rise applies to conditional values.
 */
public final class NewGuiGroup extends NewGuiValue {

   private final SettingGroup settingGroup;
   private final List children = new ArrayList();
   private boolean built;

   public NewGuiGroup(SettingGroup setting) {
      super(setting);
      this.settingGroup = setting;
   }

   private void build() {
      if (this.built) {
         return;
      }
      this.built = true;
      this.children.clear();
      List childList = this.settingGroup.getChildren();
      if (childList == null) {
         return;
      }

      for (Object object : childList) {
         if (!(object instanceof Setting)) {
            continue;
         }
         Setting child = (Setting)object;
         // children are built unconditionally; draw() re-checks isVisible()
         // so mode value groups appear/disappear with the selected mode
         NewGuiValue component = NewGuiValueFactory.create(child);
         if (component != null) {
            this.children.add(component);
         }
      }
   }

   private boolean showChildren() {
      return this.settingGroup.isExpanded() && this.settingGroup.isVisible();
   }

   @Override
   public void draw(double x, double y, int alpha) {
      this.x = x;
      this.y = y;
      this.alpha = alpha;
      this.frameDelta();
      this.build();

      String label = this.settingGroup.getDisplayName() + ":";
      CustomFontUtil font = NewGuiFonts.font(16);
      // group headers use the accent color so sub-settings (e.g. the settings
      // of the selected mode) are visually distinguished from plain rows
      font.drawString(label, x, y, NewGuiColors.withAlpha(NewGuiContext.accent, Math.min(alpha, 230)));

      double childY = y + 15.0;
      if (this.showChildren()) {
         for (Object object : this.children) {
            NewGuiValue component = (NewGuiValue)object;
            if (!component.isVisible()) {
               continue;
            }
            component.draw(x + 10.0, childY, alpha);
            childY += component.getHeight();
         }
      }

      this.height = 15.0 + (this.showChildren() ? childY - (y + 15.0) : 0.0);
   }

   @Override
   public boolean click(double mouseX, double mouseY, int button) {
      this.build();

      if (this.showChildren()) {
         double childY = this.y + 15.0;
         for (Object object : this.children) {
            NewGuiValue component = (NewGuiValue)object;
            if (!component.isVisible()) {
               continue;
            }
            if (component.click(mouseX, mouseY, button)) {
               return true;
            }
            childY += component.getHeight();
         }
      }

      if (NewGuiRender.hover(this.x, this.y - 3.5, NewGuiContext.hitWidth(this.x), 15.0, mouseX, mouseY)) {
         this.settingGroup.setExpanded(!this.settingGroup.isExpanded());
         return true;
      }
      return false;
   }

   @Override
   public void release() {
      this.build();
      for (Object object : this.children) {
         ((NewGuiValue)object).release();
      }
   }

   @Override
   public void key(char typedChar, int keyCode) {
      this.build();
      if (this.showChildren()) {
         for (Object object : this.children) {
            ((NewGuiValue)object).key(typedChar, keyCode);
         }
      }
   }

   public List getChildren() {
      return this.children;
   }
}
