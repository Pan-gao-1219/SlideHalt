package cn.zhihua.focus;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.ArrayDeque;

final class PageReader {
    private static final int BUDGET=220;
    private static String value(CharSequence text) { return text==null ? "" : text.toString(); }

    // Breadth first, so a long comment list cannot consume the entire budget ahead of the player.
    @SuppressWarnings("deprecation")
    static FeedRule read(AccessibilityNodeInfo root, Rect frame) {
        FeedRule rule=new FeedRule();
        boolean shopping=StoreFeed.PACKAGES.contains(value(root.getPackageName()));
        ArrayDeque<AccessibilityNodeInfo> pending=new ArrayDeque<>();
        pending.add(root);
        int remaining=BUDGET;
        Rect r=new Rect();
        try {
            while (!pending.isEmpty()) {
                AccessibilityNodeInfo n=pending.remove();
                try {
                    if (!n.isVisibleToUser() && n!=root) continue;
                    if (n.isPassword() || n.isEditable() && n.isFocused()) {
                        rule.sensitive=true;
                        break;
                    }
                    if (n.isEditable()) continue;
                    n.getBoundsInScreen(r);
                    if (!r.intersect(frame)) continue;
                    String id=value(n.getViewIdResourceName());
                    id=id.substring(id.lastIndexOf('/')+1);
                    rule.node(value(n.getClassName()),id,100*r.width()/frame.width(),
                        100*r.height()/frame.height(),n.isScrollable());
                    int x=100*(r.centerX()-frame.left)/frame.width();
                    int y=100*(r.centerY()-frame.top)/frame.height();
                    boolean compact=r.width()<frame.width()*.43f && r.height()<frame.height()*.23f;
                    if(shopping) {
                        rule.store.node(value(n.getClassName()),id,x,y,100*r.width()/frame.width(),
                                100*r.height()/frame.height(),n.isClickable());
                        boolean selected=n.isSelected() || n.isChecked();
                        rule.store.label(n.getContentDescription(),x,y,selected);
                        if(compact || n.isClickable() || y>=74) rule.store.label(n.getText(),x,y,selected);
                    }
                    if (compact || n.isClickable() || n.getContentDescription()!=null) {
                        rule.label(n.getContentDescription(),x,y,compact);
                        if (compact || n.isClickable()) rule.label(n.getText(),x,y,compact);
                    }
                    if (rule.sensitive) break;
                    for(int i=0; i<n.getChildCount() && remaining>0; i++) {
                        remaining--;
                        AccessibilityNodeInfo child=n.getChild(i);
                        if (child!=null) pending.add(child);
                    }
                } finally {
                    if (n!=root) n.recycle();
                }
            }
        } finally {
            for (AccessibilityNodeInfo n: pending) n.recycle();
        }
        return rule;
    }
}
