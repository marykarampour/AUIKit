package com.prometheussoftware.auikit.classes;

import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import com.prometheussoftware.auikit.model.Identifier;
import com.prometheussoftware.auikit.utility.ArrayUtility;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class UITargetManager {

    public static class Actions {
        public Map<Object, UITargetDelegate.TouchDown> touchDown = new HashMap();
        public Map<Object, UITargetDelegate.TouchUp> touchUp = new HashMap();
        public Map<Object, UITargetDelegate.KeyDown> keyDown = new HashMap();
        public Map<Object, UITargetDelegate.KeyUp> keyUp = new HashMap();

        public static <T extends UITargetDelegate> T delegateForControlEvent (Actions actions,UITargetDelegate.UIControlEvent event, Object object) {
            if (actions == null) return null;
            switch (event) {
                case TouchDown: return (T) actions.touchDown.get(object);
                case TouchUp:   return (T) actions.touchUp.get(object);
                case KeyDown:   return (T) actions.keyDown.get(object);
                case KeyUp:     return (T) actions.keyUp.get(object);
                default:        return null;
            }
        }

        public void addTargetToDelegates(Object ID, UITargetDelegate target) {
            addTargetToDelegates(this, ID, target);
        }

        public static void addTargetToDelegates(Actions actions, Object ID, UITargetDelegate target) {
            if (actions == null) return;
            if (target instanceof UITargetDelegate.TouchDown)
                actions.touchDown.put(ID, (UITargetDelegate.TouchDown) target);
            else if (target instanceof UITargetDelegate.TouchUp)
                actions.touchUp.put(ID, (UITargetDelegate.TouchUp) target);
            else if (target instanceof UITargetDelegate.KeyDown)
                actions.keyDown.put(ID, (UITargetDelegate.KeyDown) target);
            else if (target instanceof UITargetDelegate.KeyUp)
                actions.keyUp.put(ID, (UITargetDelegate.KeyUp) target);
        }
    }

    //control -> manager -> actions ->
    //obj1 [- - - -]
    //obj2 [- - - -]
    private Map<Object, Actions> targets = new HashMap();
    private Delegate delegate;

    /** Default is true. If true it allows a single key in targets map
     * have multiple targets, that is addTarget will add to this array,
     * and all of the corresponding actions will be triggered on a touch
     * event.
     * This allows:
     * true  -> t1a1 t2a1 - t1a1 t1a1 - t1a1 t1a2 - t1a1 t2a2
     * false -> t1a1 t2a1 -           -           - t1a1 t2a2
     *
     * @apiNote Set this to false in case of table views since they tend
     * to relaod and recycle views multiple times, resulting in targets
     * being re-added inadvertently. */
    private boolean multiTargetEnabled = true;

    static {
        Identifier.Register(UITargetManager.class);
    }

    public UITargetManager(Delegate delegate) {
        super();
        this.delegate = delegate;
    }

    //region events

    public boolean handleOnKeyDown(int keyCode, KeyEvent event) {
        for (Object ID : targets.keySet()) {
            Actions actions = targets.get(ID);
            for (Object obj : actions.keyDown.keySet()) {
                UITargetDelegate.KeyDown target = actions.keyDown.get(obj);
                if (!delegate.targetWillSetKey(target, true)) return false;
                target.keyPressed(delegate, keyCode);
            }
        }
        return true;
    }

    public boolean handleOnKeyUp(int keyCode, KeyEvent event) {
        for (Object ID : targets.keySet()) {
            Actions actions = targets.get(ID);
            for (Object obj : actions.keyUp.keySet()) {
                UITargetDelegate.KeyUp target = actions.keyUp.get(obj);
                if (!delegate.targetWillSetKey(target, false)) return false;
                target.keyReleased(delegate, keyCode);
            }
        }
        return true;
    }

    public boolean handleOnTouch(View v, MotionEvent event) {
        ArrayList<UITargetDelegate> arr = new ArrayList();

        for (Object ID : targets.keySet()) {
            Actions actions = targets.get(ID);
            if (actions == null) continue;

            if (event.getAction() == MotionEvent.ACTION_UP) {
                for (Object obj : actions.touchUp.keySet()) {
                    UITargetDelegate target = actions.touchUp.get(obj);
                    if (!delegate.targetWillSetTouch(target, false)) return false;
                    arr.add(target);
                }
            }
            else if (event.getAction() == MotionEvent.ACTION_DOWN) {
                for (Object obj : actions.touchDown.keySet()) {
                    UITargetDelegate target = actions.touchDown.get(obj);
                    if (!delegate.targetWillSetTouch(target, true)) return false;
                    arr.add(target);
                }
            }
        }

        handleTouchEvent(arr, 0);
        return true;
    }

    private void handleTouchEvent (ArrayList<UITargetDelegate> targetDelegates, int index) {
        if (targetDelegates.size() <= index) return;
        UITargetDelegate target = targetDelegates.get(index);

        if (target instanceof UITargetDelegate.TouchUp) {
            UITargetDelegate.TouchUp touchUp = (UITargetDelegate.TouchUp) target;
            touchUp.controlReleased(delegate);
        }
        else if (target instanceof UITargetDelegate.TouchDown) {
            UITargetDelegate.TouchDown touchDown = (UITargetDelegate.TouchDown) target;
            touchDown.controlPressed(delegate);
        }

        handleTouchEvent(targetDelegates, index+1);
    }

    //endregion

    //region targets

    public void setTarget(UITargetDelegate.TouchUp target) {
        setTarget(target, this);
    }

    public void setKeyTarget(UITargetDelegate.KeyUp target) {
        setKeyTarget(target, this);
    }

    /** @apiNote It does not distinguish between different instances
     * of the same lambda, user must be careful not to add the
     * same target multiple times, that would result in the
     * lambda being executed multiple times. Set
     *  multiTargetEnabled = false to guarantee unique action on each
     *  touch event */
    public void addTarget(Object ID, UITargetDelegate target) {
        addTarget(ID, target, ID);
    }

    public void setTarget(UITargetDelegate.TouchUp target, Object identifier) {
        Actions actions = targets.get(this);
        if (actions == null) {
            actions = new Actions();
            targets.put(this, actions);
        }

        Actions.addTargetToDelegates(actions, identifier, target);
    }

    public void setKeyTarget(UITargetDelegate.KeyUp target, Object identifier) {
        Actions actions = targets.get(this);
        if (actions == null) {
            actions = new Actions();
            targets.put(this, actions);
        }

        Actions.addTargetToDelegates(targets.get(this), identifier, target);
    }

    /** @apiNote It does not distinguish between different instances
     * of the same lambda, user must be careful not to add the
     * same target multiple times, that would result in the
     * lambda being executed multiple times. Set
     *  multiTargetEnabled = false to guarantee unique action on each
     *  touch event */
    public void addTarget(Object ID, UITargetDelegate target, Object identifier) {
        Actions actions = targets.get(ID);
        if (actions == null) {
            actions = new Actions();
            targets.put(ID, actions);
        }

        Actions.addTargetToDelegates(actions, identifier, target);
    }

    /** Sample identifier of:
     * com.prometheussoftware.auikit.tableview.-$$Lambda$UITableViewHolder$Cell$v2easIbfya2-GSyqkKBKhC2F3Oo
     * would be:
     * com.prometheussoftware.auikit.tableview.-$$Lambda$UITableViewHolder$Cell */
    private String identifierForTarget (UITargetDelegate target) {

        List components = ArrayUtility.arrayList(target.getClass().toString().split("\\$"));
        if (1 < components.size()) {
            components.remove(components.size()-1);
            return components.toString();
        }
        return "";
    }

    public void addTouchDownTarget(Object ID, UITargetDelegate.TouchDown target) {
        addTarget(ID, target);
    }

    public void addTouchUpTarget(Object ID, UITargetDelegate.TouchUp target) {
        addTarget(ID, target);
    }

    public void addKeyDownTarget(Object ID, UITargetDelegate.KeyDown target) {
        addTarget(ID, target);
    }

    public void addKeyUpTarget(Object ID, UITargetDelegate.KeyUp target) {
        addTarget(ID, target);
    }

    public void removeTarget(UITargetDelegate target) {
        targets.remove(target);
    }

    public Map<Object, Actions> getTargets() {
        return targets;
    }

    public boolean isMultiTargetEnabled() {
        return multiTargetEnabled;
    }

    public void setMultiTargetEnabled(boolean multiTargetEnabled) {
        this.multiTargetEnabled = multiTargetEnabled;
    }

    //endregion

    public interface Delegate extends UITargetDelegate.Sender {
        /** @apiNote Called just before controlPressed or controlReleased are triggered. */
        boolean targetWillSetTouch(UITargetDelegate target, boolean down);

        /** @apiNote Called just before keyPressed or keyReleased are triggered. */
        boolean targetWillSetKey(UITargetDelegate target, boolean down);
    }
}
