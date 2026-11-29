package com.prometheussoftware.auikit.tableview;

import com.prometheussoftware.auikit.classes.UIEdgeInsets;
import com.prometheussoftware.auikit.uiview.UIView;
import com.prometheussoftware.auikit.uiview.protocols.ViewCreation;

public class SingleViewTableViewCell <V extends UIView> extends BaseTableViewCell {

    private V view;

    public SingleViewTableViewCell() {
        this(new UIEdgeInsets());
    }

    public SingleViewTableViewCell(STYLE style) {
        super(style);
        setSelectionStyle(SELECTION_STYLE.NONE);
        setInsets(new UIEdgeInsets());
        constructView();
    }

    public SingleViewTableViewCell (UIEdgeInsets insets) {
        super();
        setSelectionStyle(SELECTION_STYLE.NONE);
        setInsets(insets);
        constructView();
    }

    public SingleViewTableViewCell (ViewCreation<V> handler) {
        this(new UIEdgeInsets(), handler);
    }

    public SingleViewTableViewCell (UIEdgeInsets insets, ViewCreation<V> handler) {
        this(STYLE.DEFAULT, new UIEdgeInsets(), handler);
    }

    public SingleViewTableViewCell (STYLE style, UIEdgeInsets insets, ViewCreation<V> handler) {
        super(style);
        setSelectionStyle(SELECTION_STYLE.NONE);
        setInsets(insets);
        setView(handler.view());
    }

    public void constructView() {
        setView((V) new UIView());
    }

    public V getView() {
        return view;
    }

    public void setView(V view) {
        setContentViewForSuperview(view, contentView, getInsets(), () -> {
            this.view.removeFromSuperview();
        });
        this.view = view;
    }
}
