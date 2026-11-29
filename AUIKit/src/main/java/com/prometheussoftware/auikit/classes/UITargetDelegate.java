package com.prometheussoftware.auikit.classes;

public interface UITargetDelegate {

    interface Sender { }

    @FunctionalInterface
    interface TouchDown extends UITargetDelegate {
        void controlPressed(Sender sender);
    }

    @FunctionalInterface
    interface TouchUp extends UITargetDelegate {
        void controlReleased(Sender sender);
    }

    @FunctionalInterface
    interface KeyDown extends UITargetDelegate {
        void keyPressed(Sender sender, int keyCode);
    }

    @FunctionalInterface
    interface KeyUp extends UITargetDelegate {
        void keyReleased(Sender sender, int keyCode);
    }

    enum UIControlEvent {
        None,
        TouchDown,
        TouchUp,
        KeyDown,
        KeyUp;

        public UIControlEvent eventForTargetDelegate (UITargetDelegate delegate) {
            if (delegate instanceof UITargetDelegate.TouchDown)
                return TouchDown;
            else if (delegate instanceof UITargetDelegate.TouchUp)
                return TouchUp;
            else if (delegate instanceof UITargetDelegate.KeyDown)
                return KeyDown;
            else if (delegate instanceof UITargetDelegate.KeyUp)
                return KeyUp;
            return None;
        }
    }
}
