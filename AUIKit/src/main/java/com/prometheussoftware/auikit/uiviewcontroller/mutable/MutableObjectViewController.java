package com.prometheussoftware.auikit.uiviewcontroller.mutable;

import android.text.SpannableStringBuilder;
import android.view.Gravity;

import com.prometheussoftware.auikit.callback.ObjectCallback;
import com.prometheussoftware.auikit.callback.SuccessErrorCallback;
import com.prometheussoftware.auikit.callback.ViewControllerCallback;
import com.prometheussoftware.auikit.classes.LabelAttributes;

import com.prometheussoftware.auikit.classes.UIEdgeInsets;
import com.prometheussoftware.auikit.classes.UITargetDelegate;
import com.prometheussoftware.auikit.common.App;
import com.prometheussoftware.auikit.common.Dimensions;
import com.prometheussoftware.auikit.genericviews.UICheckbox;
import com.prometheussoftware.auikit.model.ArrayPropertyProtocol;
import com.prometheussoftware.auikit.model.BaseModel;
import com.prometheussoftware.auikit.model.IndexPath;
import com.prometheussoftware.auikit.model.mutable.MutableProtocol;
import com.prometheussoftware.auikit.model.mutable.MutableUpdateObject;
import com.prometheussoftware.auikit.tableview.UITableViewCell;
import com.prometheussoftware.auikit.tableview.UITableViewProtocol;
import com.prometheussoftware.auikit.uiview.UIBarButton;
import com.prometheussoftware.auikit.uiview.UIContainerView;
import com.prometheussoftware.auikit.uiview.UIDatePickerView;
import com.prometheussoftware.auikit.uiview.UIInputView;
import com.prometheussoftware.auikit.uiview.UIScrollview;
import com.prometheussoftware.auikit.uiview.UIStackedViews;
import com.prometheussoftware.auikit.uiview.UITextField;
import com.prometheussoftware.auikit.uiview.UITextView;
import com.prometheussoftware.auikit.uiview.UIView;
import com.prometheussoftware.auikit.uiview.protocols.UIControlProtocol;
import com.prometheussoftware.auikit.uiview.protocols.UIEditingAccessoryProtocol;
import com.prometheussoftware.auikit.uiview.protocols.ViewContentProtocol;
import com.prometheussoftware.auikit.tableview.BaseTableViewCell;
import com.prometheussoftware.auikit.uiview.protocols.ViewCreation;
import com.prometheussoftware.auikit.uiviewcontroller.ItemsListProtocol;
import com.prometheussoftware.auikit.uiviewcontroller.UIViewController;
import com.prometheussoftware.auikit.uiviewcontroller.ViewControllerTransition;
import com.prometheussoftware.auikit.utility.ArrayUtility;
import com.prometheussoftware.auikit.utility.ObjectUtility;
import com.prometheussoftware.auikit.utility.StringUtility;
import com.prometheussoftware.auikit.utility.UIAlert;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public abstract class MutableObjectViewController <ObjectType extends BaseModel & MutableProtocol.Field, UpdateObjectType extends BaseModel & MutableProtocol.Field> extends UIViewController implements MutableProtocol.ViewController<ObjectType,UpdateObjectType, MutableUpdateObject<ObjectType,UpdateObjectType>>, ViewControllerTransition, ItemsListProtocol.VC, ItemsListProtocol.EditingListVC, ItemsListProtocol.VCTransitionDelegate, ItemsListProtocol.UpdateDelegate, ViewControllerTransition.Delegate, UITableViewProtocol.TableViewData {

    private class Section <V extends UIView & UIControlProtocol & UIEditingAccessoryProtocol> extends UIView {
        private UIView header;
        private UIView footer;
        private UIStackedViews.Vertical<V> cells;

        Section() {
            super();
        }

        public void setHeader(UIView header) {
            removeSubview(this.header);
            this.header = header;
            addSubview(header);
        }

        public void setFooter(UIView footer) {
            removeSubview(this.footer);
            this.footer = footer;
            addSubview(footer);
        }

        public void setCellViews(ArrayList<UIView> cells, Map<Integer, Integer> sizes) {
            removeSubview(this.cells);
            this.cells = new UIStackedViews.Vertical(cells.size(), 0, 0, 0, sizes, new ViewCreation() {
                @Override
                public UIView view(int index) {
                    return cells.get(index);
                }
            });
            addSubview(this.cells);
        }

        V cellForRowAtIndexPath(IndexPath indexPath) {
            if (cells == null) return null;
            return cells.viewAtIndex(indexPath.row);
        }

        @Override
        public void constraintLayout() {}

        protected void constraintLayout(int width, int headerHeight, int footerHeight) {

            constraintHeightForView(header, headerHeight);
            constraintWidthForView(header, width);
            constraintHeightForView(footer, footerHeight);
            constraintWidthForView(footer, width);
            //TODO: Style grouped has insets and round corners
            constraintWidthForView(cells, width);

            constraintVerticallyAllSides(subUIViews(), 0, false);
            applyConstraints();
        }
    }

    private UIScrollview scrollview;
    private boolean isEditable;
    private IndexPath selectedIndexPath;
    private ItemsListProtocol.SelectionActionHandler selectedActionHandler;
    private ItemsListProtocol.UpdateDelegate updateDelegate = this;
    private MutableProtocol.TransitionDelegate transitionMutableVCDelegate;
    public boolean allowsMultipleSelection;

    protected Map<Integer, Set> selectedSets = new HashMap<>();
    protected Map<Integer, UIDatePickerView> dateCellInfoObjects = new HashMap();
    private List<Section> sections = new ArrayList();

    public MutableObjectViewController() {
        super();
        init();
    }

    @Override
    public UIViewController init() {
        UIViewController self = super.init();
        initSelectedActionHandler();
        return self;
    }

    @Override
    public void viewDidLoad() {
        super.viewDidLoad();
        scrollview = new UIScrollview();
        view().addSubview(scrollview);
        constraintViews();
    }

    @Override
    public void initIsEditable() {
        setIsEditable(true);
    }

    public boolean isEditable() {
        return isEditable;
    }

    public void setIsEditable(boolean editable) {
        isEditable = editable;;

        if (isEditable && canEditListsByDefault()) setEditing(true);

        updateDatesWithUpdateObject(object().UpdatedObject);
        if (hasMutableNavbar()) setAsNavBarTarget();
        reload();
    }

    protected boolean hasMutableNavbar() {
        return true;
    }

    @Override
    public void didSetObject(MutableUpdateObject<ObjectType, UpdateObjectType> obj) {
        initIsEditable();
        resetSelectedSets();
    }

    /** @brief Call in setObject after setting the object. */
    protected void didSetMutableObject(MutableUpdateObject<ObjectType, UpdateObjectType> obj) {
        didSetObject(obj);
        if (!(obj instanceof MutableUpdateObject)) return;
        obj.UpdatedObject.setUpdateDelegate(this);
        didResetUpdateObject(obj.UpdatedObject);
    }

    @Override
    public void updateObjectDidUpdateKey(MutableProtocol.Field object, String key) {
        MutableProtocol.ViewController.super.updateObjectDidUpdateKey(object, key);
    }

    @Override
    public void updateObjectWithCompletion(MutableProtocol.UpdateCallback completion) {
        completion.onSuccess(false);
        completion.onFailure(null);
    }

    @Override
    public void saveObjectWithCompletion(MutableProtocol.SaveCallback completion) {
        completion.onSuccess(null);
        completion.onFailure(null);
    }

    @Override
    public boolean canUpdate() {
        return false;
    }

    @Override
    public void prepareDataForUpdate() {
        dateCellInfoObjects.forEach((Integer key, UIDatePickerView value) -> {
            object().UpdatedObject.setValueForSectionType(value.info.date, key);
        });
    }

    @Override
    public <T extends UpdateObjectType> void didResetUpdateObject(T object) {
        updateDatesWithUpdateObject(object);
        //registerKVO();
        reload();
    }

    private void updateDatesWithUpdateObject(MutableProtocol.Field object) {
    }

    @Override
    public void dispatchDelegateForSaveDone() {
        defaultDispatchDelegateForSaveDone();
    }

    /** @brief By default calls dispathTransitionDelegateToReturnWithObject(object().UpdatedObject). */
    protected void defaultDispatchDelegateForSaveDone() {
        dispathTransitionDelegateToReturnWithObject(object().UpdatedObject);
    }

    /** @brief This is called when save is pressed. It calls updateObjectWithCompletion or saveObjectWithCompletion.
     * If completion = nil, it will shows success failure error alerts, otherwise it will perform the completion with no alerts.
     * @note Default completion is nil. Set  performSaveOrUpdateObjectCompletionHandler to perform other actions. */
    protected void performSaveOrUpdateObjectWithCompletion (SuccessErrorCallback completion) {

        if (canUpdate()) {
            updateObjectWithCompletion(new MutableProtocol.UpdateCallback() {
                @Override
                public void onSuccess(boolean result) {
                    if (completion != null) {
                        completion.done(result, null);
                    }
                    else {
                        successResultCompletion().onSuccess(result);
                    }
                }

                @Override
                public void onFailure(Error error) {
                    if (completion != null) {
                        completion.done(false, error);
                    }
                    else {
                        successResultCompletion().onFailure(error);
                    }
                }
            });
        }
        else {
            saveObjectWithCompletion(new MutableProtocol.SaveCallback() {
                @Override
                public void onSuccess(Object ID) {
                    if (completion != null) {
                        didFinishUpdateWithResultID(ID);
                        completion.done(ID != null, null);
                    }
                    else {
                        IDResultCompletion().onSuccess(ID);
                    }
                }

                @Override
                public void onFailure(Error error) {
                    IDResultCompletion().onFailure(error);
                }
            });
        }
    }

    /** @brief Called when right bar button item is ressed. By default does:
     @code
     prepareDataForUpdate();
     if (performDefaultSavePressedAction()) {
        dispatchDelegateForSaveDone();
        return;
     }
     performSaveOrUpdateObjectWithCompletion(null);
     @endcode
     */
    protected void handleSavePressed() {
        if (!canPerformSaveObject()) {
            handleAbortSaveObject();
            return;
        }

        prepareDataForUpdate();

        if (performDefaultSavePressedAction()) {
            dispatchDelegateForSaveDone();
            return;
        }

        if (canHandleSaveObject())
            handleSaveObject();
        else
            performSaveOrUpdateObjectWithCompletion(performSaveOrUpdateObjectCompletionHandler());
    }

    @Override
    public void setNavBarItems() {
        setMutableNavBarItems();
    }

    @Override
    public boolean hasButtonOfType(UIBarButton.TYPE type) {
        return isEditable;
    }

    @Override
    public Object saveObject() {
        return object();
    }

    @Override
    public boolean isEnabledButtonOfType(UIBarButton.TYPE type) {
        return true;
    }

    @Override
    public UITargetDelegate.TouchUp actionForButtonOfType(UIBarButton.TYPE type) {
        switch (type) {
            case SYSTEM_SAVE:
                return sender -> handleSavePressed();
            case RESET:
                return sender -> reset();
            default:
                return null;
        }
    }

    /** @brief Handles action performed when pressing the reset button.
    Resets the object and calls didResetUpdateObject:
    Default in MKUMutableObjectTableViewController is:.
     @code
     object().reset();
     didResetUpdateObject(object().UpdatedObject);
     @endcode
     */
    protected void reset() {
        object().reset();
        didResetUpdateObject(object().UpdatedObject);
        dispathTransitionDelegateToReturnWithResult(RESULT_TYPE.FAILURE, object().UpdatedObject);
    }

    /** @brief Checks for successful result and shows an appropriate alert and dispatchDelegateForSaveDone if successful. */
    protected void handleSaveObjectCompletionWithSuccess (Boolean success, Object ID, Error error) {
        if (error == null && success) {
            if (ID != null)
                didFinishUpdateWithResultID(ID);
            if (showSaveSuccessAlert())
                UIAlert.OKAlert(App.constants().Save_Successful_STR());
            dispatchDelegateForSaveDone();
        }
        else if (error != null) {
            UIAlert.OKAlert(App.constants().Update_Failed_Title_STR(), error.getLocalizedMessage());
        }
    }

    /** @brief Performs handleSaveObjectCompletionWithSuccess: ID: error: */
    protected MutableProtocol.SaveCallback IDResultCompletion() {
        return new MutableProtocol.SaveCallback() {
            @Override
            public void onSuccess(Object ID) {
                handleSaveObjectCompletionWithSuccess(ID != null, ID, null);
            }

            @Override
            public void onFailure(Error error) {
                handleSaveObjectCompletionWithSuccess(false, 0, error);
            }
        };
    }

    /** @brief Performs handleSaveObjectCompletionWithSuccess: ID: error: */
    protected MutableProtocol.UpdateCallback successResultCompletion() {
        return new MutableProtocol.UpdateCallback() {
            @Override
            public void onSuccess(boolean result) {
                handleSaveObjectCompletionWithSuccess(result, 0, null);
            }

            @Override
            public void onFailure(Error error) {
                handleSaveObjectCompletionWithSuccess(false, 0, error);
            }
        };
    }

    @Override
    public SuccessErrorCallback performSaveOrUpdateObjectCompletionHandler() {
        return null;
    }

    @Override
    public <T extends UpdateObjectType> void setUpdatedObject(T updatedObject) {
        MutableUpdateObject obj = (MutableUpdateObject) ObjectUtility.objectWithParams(classForObject(), new ObjectUtility.Params(updatedObject.getClass(), updatedObject));
        setObject(obj);
    }

    @Override
    public Object returnedInSelectObject() {
        return selectedSets;
    }

    @Override
    public boolean userInteractionEnabledForSingleCellAtIndexPath(IndexPath indexPath) {
        return isEditable;
    }

    @Override
    public boolean hasAccessoryForSection(int section) {
        MutableProtocol.FIELD_TYPE type = typeForSection(section);
        return  (type != MutableProtocol.FIELD_TYPE.LABEL) &&
                (canSelectSection(section) || hasTypesForSection(section)) &&
                canTransitionToPresentingSelectionVCInSection(section);
    }

    @Override
    public boolean canSelectSection(int section) {
        return !isDateSection(section);
    }

    @Override
    public boolean canEditSection(int section) {
        if (!isEditable)
            return false;
        return isEditableSectionType(section);
    }

    @Override
    public boolean hideSection(int section) {
        return false;
    }

    @Override
    public boolean isHeaderSection(int section) {
        return hasTitleForHeaderInSection(section);
    }

    @Override
    public boolean shouldHideSelectionSection(int section) {
        return false;
    }

    private boolean shouldHideCommentSection(int section) {
        return !isEditableSectionType(section) && valueForSection(section).isEmpty();
    }

    @Override
    public boolean canTransitionToPresentingSelectionVCInSection(int section) {
        return true;
    }

    @Override
    public String titleForSection(int section) {
        return object().UpdatedObject.titleForSectionType(section);
    }

    @Override
    public String subtitleForSection(int section) {
        return "";
    }

    @Override
    public String placeholderTitleForSection(int section) {
        return "";
    }

    @Override
    public String valueForSection(int section) {
        return object().UpdatedObject.stringValueForSectionType(section);
    }

    @Override
    public SpannableStringBuilder attributedValueForSection(int section) {
        return null;
    }

    @Override
    public SpannableStringBuilder attributedSubvalueForSection(int section) {
        return null;
    }

    @Override
    public String labelDelimiterForSection(int section) {
        return "";
    }

    @Override
    public String sublabelDelimiterForSection(int section) {
        return "";
    }

    @Override
    public String subvalueForSection(int section) {
        return "";
    }

    @Override
    public boolean boolValueForSection(int section) {
        return object().UpdatedObject.boolValueForSectionType(section);
    }

    @Override
    public int rowForFieldAtIndexInSection(int index, int section) {
        List<Integer> nums = new ArrayList<>(object().UpdatedObject.objectTypesForSectionType(section));
        return ArrayUtility.safeGet(nums, index);
    }

    @Override
    public boolean isHiddenFieldAtIndexInSection(int index, int section) {
        return false;
    }

    @Override
    public UITargetDelegate.TouchUp actionForSection(int section) {
        return MutableProtocol.ViewController.super.actionForSection(section);
    }

    @Override
    public UIView.ALIGNMENT checkboxButtonPositionForSection(int section) {
        return null;
    }

    @Override
    public int checkboxButtonHeightForSection(int section) {
        return 0;
    }

    @Override
    public int checkboxButtonRowHeightForSection(int section) {
        return 0;
    }

    @Override
    public int checkboxButtonWidthForSection(int section) {
        return 0;
    }

    @Override
    public void switchBoolValueAtIndexPath(IndexPath indexPath) {
        object().UpdatedObject.switchBoolValueForSectionType(indexPath.section);
        didSwitchBoolValueAtIndexPath(indexPath);
    }

    @Override
    public void didSwitchBoolValueAtIndexPath(IndexPath indexPath) {
        reload();
    }

    //region list

    private int numberOfRowsInListSection(int section) {
        int count = ArrayUtility.nonnullArrayList(listItemsForListInSection(section)).size();
        int type = listTypeForListInSection(section);

        return isEditing() && canAddItemToListOfType(type) ? count + 1 : count;
    }

    public boolean isAddIndexPath (IndexPath indexPath) {
        if (typeForSection(indexPath.section) != MutableProtocol.FIELD_TYPE.LIST)
            return false;

        int count = listItemsForListInSection(indexPath.section).size();
        return count <= indexPath.row;
    }

    public IndexPath indexPathForItem (ViewContentProtocol.Placeholder item) {
        for (int i=0; i<numberOfSectionsInTableView(); i++) {
            MutableProtocol.FIELD_TYPE type = typeForSection(i);
            if (type != MutableProtocol.FIELD_TYPE.LIST) continue;

            List arr = listItemsForListInSection(i);
            if (arr.contains(item)) {
                return new IndexPath(i, arr.indexOf(item));
            }
        }
        return null;
    }

    public <T extends ViewContentProtocol.Placeholder> void setItemsForListOfType(List<T> items, int type) {
        ArrayList arr = listItemsForListOfType(type);
        arr.clear();
        ArrayUtility.addUniqueObjectsFromArray(arr, items);
        object().UpdatedObject.setValueForSectionType(arr, type);
        updateListOfType(type);
    }

    public <T extends ViewContentProtocol.Placeholder> void setItemsForListOfType(ArrayPropertyProtocol<T> items, int type) {
        object().UpdatedObject.setValueForSectionType(items, type);
        updateListOfType(type);
    }

    private void updateListOfType(int type) {
        Map<Integer, Set> selectedSets = this.selectedSets;
        resetSelectedSets();
        this.selectedSets = selectedSets;
        reload();
        didFinishUpdatesInListOfType(type);
    }

    public <T extends ViewContentProtocol.Placeholder> boolean addItemToListOfType (T item, int type) {
        if (item == null) return false;
        return addItemsToListOfType(List.of(item), type).size() == 0;
    }

    public <T extends ViewContentProtocol.Placeholder> void deleteItemFromListOfType (T item, int type) {
        if (item == null) return;
        deleteItemsFromListOfType(List.of(item), type);
    }

    public <T extends ViewContentProtocol.Placeholder> List<T> addItemsToListOfType (List<T> items,int type) {
        resetSelectedSets();
        List<IndexPath> addIndexPaths = new ArrayList<>();
        List<IndexPath> replaceIndexPaths = new ArrayList<>();

        ArrayList arr = listItemsForListOfType(type);
        List existing = ArrayUtility.addOrReplaceUniqueObjectsFromArray(arr, items);
        object().UpdatedObject.setValueForSectionType(arr, type);

        for (T item : items) {
            IndexPath path = indexPathForItem(item);
            if (path != null) {
                if (existing.contains(item))
                    replaceIndexPaths.add(path);
                else
                    addIndexPaths.add(path);
            }
        }

        insertRowsAtIndexPaths(addIndexPaths);
        reloadIndexPaths(replaceIndexPaths);
        didFinishUpdatesInListOfType(type);

        return existing;
    }

    public <T extends ViewContentProtocol.Placeholder> void deleteItemsFromListOfType (List<T> items, int type) {
        List<IndexPath> indexPaths = new ArrayList<>();
        boolean canAdd = canAddItemToListOfType(type);

        for (T item : items) {
            IndexPath path = indexPathForItem(item);
            if (path != null)
                indexPaths.add(path);
        }

        listItemsForListOfType(type).removeAll(items);
        resetSelectedSets();
        if (canAdd) {
            removeRowsAtIndexPaths(indexPaths);
        }
        else {
            reload();
        }
        didFinishUpdatesInListOfType(type);
    }

    public void deleteAllItemsFromListOfType (int type) {
        ArrayList arr = listItemsForListOfType(type);
        arr.clear();
        object().UpdatedObject.setValueForSectionType(arr, type);
        reload();
        didFinishUpdatesInListOfType(type);
    }

    private void didFinishUpdatesInListOfType(int type) {
        if (updateDelegate != null) updateDelegate.itemsListVCDidUpdateItemsInListOfType(this, listItemsForListOfType(type), type);
    }

    @Override
    public <T extends ViewContentProtocol.Placeholder> ArrayList<T> listItemsForListOfType(int type) {
        return object().UpdatedObject.arrayForSectionType(type);
    }

    @Override
    public boolean canSelectItemsInListOfType(int type) {
        return ItemsListProtocol.VC.super.canSelectItemsInListOfType(type);
    }

    protected boolean shouldSelectItemsInListOfType (int type) {
        int max = maxMultipleSelectionForListOfType(type);
        return !allowsMultipleSelection || max == 1 || selectedSetsInListOfType(type).size() < max;
    }

    //endregion

    //region table view

    @Override
    public int heightForHeaderInSection(int section) {
        if (numberOfRowsInSection(section) == 0)
            return 0;
        if (isHeaderSection(section) && !hideSection(section))
            return hasTitleForHeaderInSection(section) ? App.constants().Table_Section_Header_Height() : App.constants().Table_Section_Header_Short_Height();
        return 0;
    }

    @Override
    public UIView viewForHeaderInSection(int section) {
        UIView view = dequeueReusableHeaderFooterInSection(section, UITableViewProtocol.ACCESSORY_VIEW_TYPE.HEADER);
        return view == null ? UITableViewProtocol.TableViewData.super.viewForHeaderInSection(section) : view;
    }

    @Override
    public int heightForNonDateRowAtIndexPath(IndexPath indexPath) {

        int section = indexPath.section;
        String value = valueForSection(section);
        boolean isEditable = canEditSection(section);

        switch (typeForSection(section)) {
            case VERTICAL_FIELD:
                return Dimensions.Int_80();

            case FIELD:
            case STEPPER_FIELD:
                return defaultTextFieldHeight();
            case CHECKBOX:
                return App.constants().Extended_Row_Height();

            case CHECKBOX_BUTTON:
                return checkboxButtonRowHeightForSection(section);

            case LIST: {
                if (isAddIndexPath(indexPath))
                    return heightForStandardSelectionCell();
                return heightForNonEditingListRowAtIndexPath(indexPath);
            }

            case TITLE_FIELD: {
                if (isEditable)
                    return heightForTextFieldCellAtIndexPath(indexPath);
                return adjustHeight(heightForTitle(titleForSection(section)) + heightForTitle(value));
            }

            case COMMENT: {
                if (isEditable)
                    return heightForTextViewCellAtIndexPath(indexPath);
                return adjustHeight(heightForTitle(titleForSection(section)) + heightForTitle(value));
            }

            case CHECKBOX_COMMENT: {
                int titleHeight = adjustHeight(heightForTitle(titleForSection(section)) + App.constants().Table_Cell_Line_Height());

                if (isEditable)
                    return indexPath.row == UITableViewProtocol.TEXTVIEW_CELL_ROW.TITLE.intValue() ? titleHeight : App.constants().TextView_Medium_Height();
                return adjustHeight(heightForTitle(titleForSection(section)) + heightForTitle(value));
            }

            case SINGLE_CELL:
                return heightForSingleCellRowAtIndexPath(indexPath);

            case BLANK: {
                if (hasNoValueOrAattributedValueInSection(section))
                    return 0;
            }

            default: {
                if (hideSection(section) || shouldHideSelectionSection(section))
                    return 0;
                return attributedHeightForRowAtIndexPath(indexPath);
            }
        }
    }

    private boolean hasNoValueOrAattributedValueInSection(int section) {
        return valueForSection(section).length() == 0 && attributedValueForSection(section) == null &&
           subvalueForSection(section).length() == 0 && attributedSubvalueForSection(section) == null;
    }

    private int adjustHeight(int height) {
        return Math.max(height, heightForStandardSelectionCell());
    }

    private int heightForTitle(String title) {
        if (title.isEmpty()) return 0;

        int height = StringUtility.height(title, 0, view().getFrame().width()) + App.constants().Table_Cell_Line_Height();
        return height;
    }

    @Override
    public int heightForSingleCellRowAtIndexPath(IndexPath indexPath) {
        return 0;
    }

    @Override
    public int attributedHeightForRowAtIndexPath(IndexPath indexPath) {
        LabelAttributes attrs = labelAttributesForSection(indexPath.section);
        return adjustHeight(attrs.heightForWidth(view().getFrame().width()));
    }

    @Override
    public UITargetDelegate.TouchUp actionForFieldButtonAtIndexPath(IndexPath indexPath) {
        StringUtility.TYPE type = textTypeForFieldAtIndexPath(indexPath);
        switch (type) {
            case INT:
            case FLOAT:
                return sender -> {
                    String value = valueForSection(indexPath.section);
                    Number numb = StringUtility.plusMinus(value);
                    if (StringUtility.isNotEmpty(numb)) {
                        object().UpdatedObject.setValueForObjectType(numb, indexPath.row);
                        reload();
                    }
                };
            default:
                return null;
        }
    }

    @Override
    public StringUtility.TYPE textTypeForFieldAtIndexPath (IndexPath indexPath) {
        return object().UpdatedObject.textTypeForObjectType(indexPath.row);
    }

    @Override
    public int numberOfRowsInSection(int section) {
        if (!hasValueForSection(section) || hideSection(section)) return 0;

        MutableProtocol.FIELD_TYPE type = typeForSection(section);

        if ((type == MutableProtocol.FIELD_TYPE.SELECTION || type == MutableProtocol.FIELD_TYPE.LABEL) &&
                shouldHideSelectionSection(section)) return 0;

        if (    type == MutableProtocol.FIELD_TYPE.TITLE_FIELD ||
                type == MutableProtocol.FIELD_TYPE.STEPPER_FIELD ||
                type == MutableProtocol.FIELD_TYPE.CHECKBOX_COMMENT ||
                type == MutableProtocol.FIELD_TYPE.COMMENT) {

            if (shouldHideCommentSection(section)) return 0;

            boolean isEditable = canEditSection(section);
            return isEditable && type != MutableProtocol.FIELD_TYPE.STEPPER_FIELD ? 2 : 1;
        }

        if (type == MutableProtocol.FIELD_TYPE.LIST)
            return numberOfRowsInListSection(section);

        return 1;
    }

    private Section sectionAtIndex(int section) {
        if (sections == null || sections.size() <= section) return null;
        return sections.get(section);
    }

    protected UIView dequeueReusableCellForIndexPath (IndexPath indexPath) {
        Section sec = sectionAtIndex(indexPath.section);
        if (sec == null) return null;
        return sec.cellForRowAtIndexPath(indexPath);
    }

    protected UIView dequeueReusableHeaderFooterInSection (int section, UITableViewProtocol.ACCESSORY_VIEW_TYPE type) {
        Section sec = sectionAtIndex(section);
        if (sec == null) return null;
        return type == UITableViewProtocol.ACCESSORY_VIEW_TYPE.HEADER ? sec.header : sec.footer;
    }

    @Override
    public UIView cellForNonDateRowAtIndexPath(IndexPath indexPath) {

        int section = indexPath.section;
        MutableProtocol.FIELD_TYPE type = typeForSection(section);
        boolean isEditable = canEditSection(section);

        switch (type) {
            case SELECTION:
            case LABEL: {
                UIView view = dequeueReusableCellForIndexPath(indexPath);
                BaseTableViewCell cell;
                if (view instanceof BaseTableViewCell)
                    cell = (BaseTableViewCell)view;
                else
                    cell = new BaseTableViewCell(UITableViewCell.STYLE.SUBTITLE);

                cell.setSelectionStyle(UITableViewCell.SELECTION_STYLE.NONE);
                cell.setAccessoryType(hasAccessoryForSection(section) ? UITableViewCell.ACCESSORY_TYPE.DISCLOSURE_INDICATOR : UITableViewCell.ACCESSORY_TYPE.NONE);

                LabelAttributes attrs = labelAttributesForSection(section);
                attrs.setAttributedTitlesForLabel(cell.getLabel(UITableViewCell.LABEL_TYPE.TEXT.intValue()), cell.getLabel(UITableViewCell.LABEL_TYPE.DETAIL_TEXT.intValue()));
                //cell.collapseEmptyLabels(); //TODO: Doesn't work causing label not be cenered

                return cell;
            }

            case CHECKBOX: {
                return radioButtonCellForIndexPath(indexPath, isEditable, false);
            }

            case FIELD: {
                if (!isEditable) {
                    return uneditableFieldCellForIndexPath(indexPath, UITableViewCell.STYLE.SUBTITLE);
                }

                UIView view = dequeueReusableCellForIndexPath(indexPath);
                IndexPath path = new IndexPath(section, rowForFieldAtIndexInSection(UIView.COLUMN_TYPE.LEFT.intValue(), section));
                UIInputView cell;
                if (view instanceof UIInputView)
                    cell = (UIInputView)view;
                else
                    cell = new UIInputView(textTypeForFieldAtIndexPath(path), textWidthForFieldAtIndexPath(path), App.constants().TableCell_Content_HorizontalMargin(), App.constants().Vertical_Margin());

                cell.getButton().setImage(buttonImageForFieldAtIndexPath(path));
                cell.getTextField().setDelegate(object().UpdatedObject);
                cell.getTextField().maxChars = 64;
                cell.getTextField().setText(valueForSection(section));
                cell.getLabel().setText(titleForSection(section));
                cell.setIndexPath(path);
                cell.getButton().setTarget(actionForFieldButtonAtIndexPath(path));

                return cell;
            }

            case TITLE_FIELD: {
                if (!isEditable) {
                    return uneditableFieldCellForIndexPath(indexPath, UITableViewCell.STYLE.SUBTITLE);
                }

                return textFieldCellForIndexPath(indexPath, titleForSection(section), object().UpdatedObject, new IndexPath(section, rowForFieldAtIndexInSection(UIView.COLUMN_TYPE.LEFT.intValue(), section)), valueForSection(section), placeholderTitleForSection(section));
            }

            case LIST: {
                int listType = listTypeForListInSection(section);

                if (isAddIndexPath(indexPath) && canAddItemToListOfType(listType)) {
                    BaseTableViewCell.Editing cell = new BaseTableViewCell.Editing();
                    cell.getLabel(UITableViewCell.LABEL_TYPE.TEXT.intValue()).setText(titleForAddCellInListOfType(listType));
                    return cell;
                }

                ViewContentProtocol.Placeholder item = listItemAtIndexPath(indexPath);
                return cellForListItemAtIndexPath(item, indexPath);
            }

            default: {
                UIView cell = singleCellForRowAtIndexPath(indexPath);
                if (cell != null) cell.setUserInteractionEnabled(userInteractionEnabledForSingleCellAtIndexPath(indexPath));
                return cell;
            }
        }
    }

    private UIView textFieldCellForIndexPath(IndexPath indexPath, String title, UITextView.TextViewDelegate delegate, IndexPath viewIndexPath, String text, String placeholder) {

        UIView view = dequeueReusableCellForIndexPath(indexPath);

        if (indexPath.row == UITableViewProtocol.TEXTVIEW_CELL_ROW.TITLE.intValue()) {

            BaseTableViewCell cell;
            if (view instanceof BaseTableViewCell)
                cell = (BaseTableViewCell)view;
            else
                cell = new BaseTableViewCell();

            cell.setSeparatorHeight(0);
            cell.setSelectionStyle(UITableViewCell.SELECTION_STYLE.NONE);
            cell.setAccessoryType(UITableViewCell.ACCESSORY_TYPE.NONE);
            cell.getLabel(UITableViewCell.LABEL_TYPE.TEXT.intValue()).setText(title);
            cell.getLabel(UITableViewCell.LABEL_TYPE.TEXT.intValue()).setNumberOfLines(2);
            return cell;
        }
        else {
            UIEdgeInsets insets = new UIEdgeInsets(App.constants().Vertical_Margin(), App.constants().TableCell_Content_HorizontalMargin(), App.constants().Vertical_Margin(), App.constants().TableCell_Content_HorizontalMargin());

            UIContainerView cell;
            if (view instanceof UIContainerView)
                cell = (UIContainerView)view;
            else
                cell = new UIContainerView(insets, new ViewCreation() {
                    @Override
                    public UIView view() {
                        UITextField view = new UITextField();
                        view.setHint(placeholder);
                        view.setText(text);
                        view.setIndexPath(viewIndexPath);
                        view.setDelegate(delegate);
                        return view;
                    }
                });

            cell.setViewBackgroundColor(App.theme().TextField_Background_Color());
            cell.setCornerRadius(App.constants().Control_Corner_Radius());
            cell.setBorderWidth(App.constants().Border_Width());
            cell.setBorderColor(App.theme().TextField_Placeholder_Color());
            return cell;
        }
    }

    private UIView uneditableFieldCellForIndexPath(IndexPath indexPath, UITableViewCell.STYLE style) {

        UIView view = dequeueReusableCellForIndexPath(indexPath);
        BaseTableViewCell cell;
        if (view instanceof BaseTableViewCell)
            cell = (BaseTableViewCell)view;
        else
            cell = new BaseTableViewCell(style);

        cell.setSelectionStyle(UITableViewCell.SELECTION_STYLE.NONE);
        cell.setAccessoryType(UITableViewCell.ACCESSORY_TYPE.NONE);
        cell.getLabel(UITableViewCell.LABEL_TYPE.TEXT.intValue()).setText(titleForSection(indexPath.section));
        cell.getLabel(UITableViewCell.LABEL_TYPE.DETAIL_TEXT.intValue()).setText(valueForSection(indexPath.section));
        return cell;
    }

    protected UICheckbox radioButtonCellForIndexPath(IndexPath indexPath, boolean enabled, boolean singleLine) {

        UIEdgeInsets insets = radioButtonCellInsetsForSection(indexPath.section);
        UIView view = dequeueReusableCellForIndexPath(indexPath);
        UICheckbox cell;
        if (view instanceof UICheckbox)
            cell = (UICheckbox)view;
        else {
            cell = (UICheckbox) ObjectUtility.objectWithParams(radioButtonCellClassForSection(indexPath.section), new ObjectUtility.Params(insets.getClass(), insets));
            cell.setMultiTargetEnabled(false);
        }

        cell.getLabel(UITableViewCell.LABEL_TYPE.TEXT.intValue()).setFont(App.theme().Medium_Bold_Font());
        cell.getLabel(UITableViewCell.LABEL_TYPE.TEXT.intValue()).setText(titleForSection(indexPath.section));
        cell.getLabel(UITableViewCell.LABEL_TYPE.TEXT.intValue()).getView().setGravity(Gravity.CENTER_VERTICAL);
        cell.checkView().setOn(boolValueForSection(indexPath.section));
        cell.checkView().setEnabled(enabled);
        cell.checkView().setUserInteractionEnabled(false);
        if (!singleLine) cell.setMultiline(UITableViewCell.LABEL_TYPE.TEXT.intValue());

        return cell;
    }

    private LabelAttributes labelAttributesForSection(int section) {
        return LabelAttributes.init(
        titleForSection(section),
        subtitleForSection(section),
        valueForSection(section),
        subvalueForSection(section),
        placeholderTitleForSection(section),
        attributedValueForSection(section),
        attributedSubvalueForSection(section),
        labelDelimiterForSection(section),
        sublabelDelimiterForSection(section));
    }

    @Override
    public void setMultiSelectEnabled(boolean multiSelectEnabled) {
        this.allowsMultipleSelection = multiSelectEnabled;
    }

    @Override
    public boolean allowsMultipleSelection() {
        return this.allowsMultipleSelection;
    }

    @Override
    public void didSelectRowAtIndexPath(IndexPath indexPath) {
        MutableProtocol.FIELD_TYPE type = typeForSection(indexPath.section);
        int section = indexPath.section;

        switch (type) {
            case CHECKBOX:
            case CHECKBOX_BUTTON:
            case CHECKBOX_COMMENT: {
                if (!canEditSection(section)) return;
                switchBoolValueAtIndexPath(indexPath);
            }
            break;

            case LABEL:
            case SELECTION:
            case SINGLE_CELL: {
                handleSelectionAtIndexPath(indexPath);
            }
            break;

            case LIST: {
                this.selectedIndexPath = indexPath;
                ViewContentProtocol.Placeholder item = listItemAtIndexPath(indexPath);
                if (item != null)
                    handleDidSelectListItemAtIndexPath(item, indexPath);
                else
                    performInsertToListOfTypeAtIndexPath(listTypeForListInSection(section), indexPath, null);
            }
            break;

            default:
                break;
        }
    }

    private void handleDidSelectListItemAtIndexPath(ViewContentProtocol.Placeholder item, IndexPath indexPath) {
        boolean selected = isSelectedRowAtIndexPath(indexPath);
        int section = indexPath.section;

        if (selectedActionHandler.action(section) == ItemsListProtocol.LIST_ITEM_SELECTED_ACTION.TRANSITION_TO_DETAIL) {
            UIViewController VC = transitioningViewControllerForItemAtIndexPath(item, indexPath).VC();
            if (VC != null)
                handleTransitionForViewController(VC, this, item, indexPath);
            else
                dispatchUpdateDelegateToSetSelected(!selected, item);
        }
        else if (selectedActionHandler.action(section) == ItemsListProtocol.LIST_ITEM_SELECTED_ACTION.SELECT ||
                selectedActionHandler.action(section) == ItemsListProtocol.LIST_ITEM_SELECTED_ACTION.SHOW_DETAIL) {
            if (selected) {
                setDeselectedObject(item, false);
            }
            else {
                int type = listTypeForListInSection(section);
                if (shouldSelectItemsInListOfType(type)) {
                    setSelectedObject(item, false);
                    didSelectListItemAtIndexPath(item, indexPath);
                }
            }

            dispatchUpdateDelegateToSetSelected(!selected, item);
            reload();

            if (selectedActionHandler.action(section) == ItemsListProtocol.LIST_ITEM_SELECTED_ACTION.SELECT &&
                    !allowsMultipleSelection)
                dispathTransitionDelegateToReturnWithObject(returnedInSelectObject());
        }
        else {
            performSelectListItemAtIndexPath(item, indexPath, selected);
        }
    }

    @Override
    public void performSelectListItemAtIndexPath(ViewContentProtocol.Placeholder item, IndexPath indexPath, boolean selected) {
        setSelectedObject(item, false);
        didSelectListItemAtIndexPath(item, indexPath);
        dispatchUpdateDelegateToSetSelected(!selected, item);
        reload();
    }

    @Override
    public void didSelectAccessoryAtIndexPath(IndexPath indexPath) {
        didSelectRowAtIndexPath(indexPath);
    }

    private void dispatchUpdateDelegateToSetSelected(boolean selected, ViewContentProtocol.Placeholder item) {
        if (updateDelegate != null) {
            updateDelegate.itemsListVCDidSetSelectedAtIndexPath(this, selected, item, indexPathForItem(item));
        }
    }

    private void setDidSelectRowAtIndexPath(UIView cell, IndexPath indexPath) {
        if (!(cell instanceof UIControlProtocol)) return;

        UIControlProtocol control = (UIControlProtocol)cell;
        control.addTarget(this, (UITargetDelegate.TouchUp) sender -> {
            didSelectRowAtIndexPath(indexPath);
        });
    }

    private void setEditingForRowAtIndexPath(UIView cell, IndexPath indexPath) {
        if (!(cell instanceof UIEditingAccessoryProtocol)) return;

        UIEditingAccessoryProtocol control = (UIEditingAccessoryProtocol)cell;
        UITableViewCell.EDITING_STYLE style = tableViewEditingStyleForRowAtIndexPath(indexPath);
        control.setEditingStyle(style);
        control.addEditingTarget(this, (UITargetDelegate.TouchUp) sender -> {
            tableViewCommitEditingStyleForRowAtIndexPath(style, indexPath);
        });
    }

    private void setAccessoryForRowAtIndexPath(UIView cell, IndexPath indexPath) {
        if (!(cell instanceof UIEditingAccessoryProtocol)) return;
        if (typeForSection(indexPath.section) == MutableProtocol.FIELD_TYPE.LIST) return;

        UIEditingAccessoryProtocol control = (UIEditingAccessoryProtocol)cell;
        control.addAccessoryTarget(this, (UITargetDelegate.TouchUp) sender -> {
            didSelectAccessoryAtIndexPath(indexPath);
        });
    }

    @Override
    public boolean tableViewCanEditRowAtIndexPath(IndexPath indexPath) {
        return typeForSection(indexPath.section) == MutableProtocol.FIELD_TYPE.LIST && canEditSection(indexPath.section);
    }

    @Override
    public UITableViewCell.EDITING_STYLE tableViewEditingStyleForRowAtIndexPath(IndexPath indexPath) {
        if (!isEditing())
            return UITableViewCell.EDITING_STYLE.NONE;
        if (isAddIndexPath(indexPath) && canAddItemToListOfType(indexPath.section))
            return UITableViewCell.EDITING_STYLE.INSERT;
        else if (canDeleteFromListOfType(indexPath.section))
            return UITableViewCell.EDITING_STYLE.DELETE;
        return UITableViewCell.EDITING_STYLE.NONE;
    }

    @Override
    public void tableViewCommitEditingStyleForRowAtIndexPath(UITableViewCell.EDITING_STYLE editingStyle, IndexPath indexPath) {

        selectedIndexPath = indexPath;
        int section = indexPath.section;
        int type = listTypeForListInSection(section);

        if (editingStyle == UITableViewCell.EDITING_STYLE.INSERT) {
            performInsertToListOfTypeAtIndexPath(type, indexPath, obj -> {
                didFinishCommitEditingStyleForRowAtIndexPath(editingStyle, indexPath);
            });
        }
        else if (editingStyle == UITableViewCell.EDITING_STYLE.DELETE) {
            ViewContentProtocol.Placeholder item = listItemAtIndexPath(indexPath);
            willDeleteItemForRowAtIndexPath(item, indexPath, new SuccessErrorCallback() {
                @Override
                public void done(boolean success, Error error) {
                    if (success && error == null) {
                        deleteItemFromListOfType(item, type);
                        didDeleteItemForRowAtIndexPath(item, indexPath);
                    }
                    else if (error != null) {
                        UIAlert.OKAlert(App.constants().Delete_Failed_STR(), error.getLocalizedMessage());
                    }
                    didFinishCommitEditingStyleForRowAtIndexPath(editingStyle, indexPath);
                }
            });
        }
    }

    protected <T extends ViewContentProtocol.Placeholder> void performInsertToListOfTypeAtIndexPath (int type, IndexPath indexPath, ObjectCallback<T> callback) {

        willAddItemToListOfType(type, obj -> {
            if (obj == null || !shouldAddItemToListOfType(obj, type)) {
                handleDidSelectListItemAtIndexPath(obj, indexPath);
            }
            else {
                addItemToListOfType(obj, type);
                didAddItemToListOfType(obj, type);
            }
            if (callback != null) callback.returns((T) obj);
        });
    }

    //endregion


    //region select

    @Override
    public void handleSelectionAtIndexPath(IndexPath indexPath) {
        int section = indexPath.section;

        if (canTransitionToPresentingSelectionVCInSection(section) && hasTypesForSection(section)) {
            ViewControllerCallback callback = createPresentingSelectionVCAtIndexPath(indexPath);
            UIViewController vc = callback.VC();
            if (callback.VC() != null)
                runOnUiThread(() -> presentSelectionVCAtIndexPath(vc, indexPath));
        }
        else {
            didSelectSection(section);
        }
    }

    @Override
    public void presentSelectionVCAtIndexPath(UIViewController VC, IndexPath indexPath) {
        if (transitionMutableVCDelegate != null && transitionMutableVCDelegate != this) {
            if (transitionMutableVCDelegate.shouldHandlePresentSelectionVCAtIndexPath(VC, indexPath)) {
                transitionMutableVCDelegate.presentSelectionVCAtIndexPath(VC, indexPath);
            }
            else {
                pushViewController(VC,true);
            }
        }
        else {
            pushViewController(VC,true);
        }
    }

    @Override
    public ViewControllerCallback transitioningViewControllerForItemAtIndexPath(ViewContentProtocol.Placeholder item, IndexPath indexPath) {
        return createPresentingSelectionVCForItemAtIndexPath(item, indexPath);
    }

    @Override
    public void presentTransitioningViewControllerWithItemAtIndexPath(ViewContentProtocol.Placeholder item, IndexPath indexPath) {
        UIViewController VC = transitioningViewControllerForItemAtIndexPath(item, indexPath).VC();
        handleTransitionToViewControllerForListItemAtIndexPath(VC, item, indexPath);
    }

    @Override
    public void handleTransitionToViewControllerForListItemAtIndexPath(UIViewController VC, UIViewController sourceVC, ViewContentProtocol.Placeholder item, IndexPath indexPath) {
        pushViewController(VC, true);
    }

    public void handleTransitionToViewControllerForListItemAtIndexPath(UIViewController VC, ViewContentProtocol.Placeholder item, IndexPath indexPath) {
        if (VC.transitionDelegate() == null) VC.setTransitionDelegate(this);
        if (!dispatchTransitionVCDelegateToTransitionToViewController(VC, this, item, indexPath))
            pushViewController(VC, true);
    }

    public boolean dispatchTransitionVCDelegateToTransitionToViewController (UIViewController VC, UIViewController sourceVC, ViewContentProtocol.Placeholder item, IndexPath indexPath) {
        if (transitionVCDelegate() != null) {
            transitionVCDelegate().handleTransitionToViewControllerForListItemAtIndexPath(VC, sourceVC, item, indexPath);
            return true;
        }
        return false;
    }

    public void dispatchTransitionVCDelegateToDismissDestinationViewController (UIViewController VC) {
        if (transitionVCDelegate() != null) transitionVCDelegate().handleDismissDestinationViewController(VC);
    }

    @Override
    public void handleDismissDestinationViewController(UIViewController VC) {
        popViewControllerAnimated(true);
    }

    @Override
    public <T extends ViewContentProtocol.Placeholder> UITableViewCell.ACCESSORY_TYPE accessoryTypeForSelectedListItemInListOfType(T item, int type) {

        int section = listSectionForListType(type);
        ItemsListProtocol.LIST_ITEM_SELECTED_ACTION action = selectedActionHandler.action(section);
        switch (action) {
            case TRANSITION_TO_DETAIL:
                return UITableViewCell.ACCESSORY_TYPE.DISCLOSURE_INDICATOR;
            case SELECT:
                return UITableViewCell.ACCESSORY_TYPE.CHECKMARK;
            default:
                return UITableViewCell.ACCESSORY_TYPE.NONE;
        }
    }

    @Override
    public <T extends ViewContentProtocol.Placeholder> UITableViewCell.ACCESSORY_TYPE accessoryTypeForDeselectedListItemInListOfType(T item, int type) {

        int section = listSectionForListType(type);
        ItemsListProtocol.LIST_ITEM_SELECTED_ACTION action = selectedActionHandler.action(section);
        switch (action) {
            case TRANSITION_TO_DETAIL:
                return UITableViewCell.ACCESSORY_TYPE.DISCLOSURE_INDICATOR;
            default:
                return UITableViewCell.ACCESSORY_TYPE.NONE;
        }
    }

    @Override
    public <T extends ViewContentProtocol.Placeholder> UITableViewCell.ACCESSORY_TYPE accessoryTypeForSingleDeselectedListItemInListOfType(T item, int type) {

        int section = listSectionForListType(type);
        ItemsListProtocol.LIST_ITEM_SELECTED_ACTION action = selectedActionHandler.action(section);
        switch (action) {
            case TRANSITION_TO_DETAIL:
                return UITableViewCell.ACCESSORY_TYPE.DISCLOSURE_INDICATOR;
            default:
                return UITableViewCell.ACCESSORY_TYPE.NONE;
        }
    }

    @Override
    public boolean isSelectedRowAtIndexPath(IndexPath indexPath) {
        int type = listTypeForListInSection(indexPath.section);
        if (!canSelectItemsInListOfType(type)) return false;
        ViewContentProtocol.Placeholder object = listItemAtIndexPath(indexPath);
        Set set = selectedSetsInListOfType(type);
        return set != null && set.contains(object);
    }

    protected Set selectedSetsInListOfType (int type) {
        return selectedSets.get(type);
    }

    @Override
    public void didSelectListItemAtIndexPath(ViewContentProtocol.Placeholder item, IndexPath indexPath) {
        if (selectedActionHandler.action(indexPath.section) == ItemsListProtocol.LIST_ITEM_SELECTED_ACTION.TRANSITION_TO_DETAIL)
            presentTransitioningViewControllerWithItemAtIndexPath(item, indexPath);
    }

    protected void setSelectedObject (ViewContentProtocol.Placeholder obj) {
        setSelectedObject(obj, false);
    }

    protected void setSelectedObject (ViewContentProtocol.Placeholder obj, boolean reload) {
        if (obj == null) return;

        IndexPath indexPath = indexPathForItem(obj);
        int type = listTypeForListInSection(indexPath.section);

        if (!canSelectItemsInListOfType(type)) return;

        Set set = selectedSetsInListOfType(type);
        Set selectedObjects = set != null ? set : new HashSet<>();

        if (!allowsMultipleSelection || maxMultipleSelectionForListOfType(type) == 1)
            selectedObjects.clear();
        if (shouldSelectItemsInListOfType(type))
            selectedObjects.add(obj);

        setSelectedObjectsWithSetInListOfType(selectedObjects, type, reload);
    }

    private void setDeselectedObject(ViewContentProtocol.Placeholder item) {
        setDeselectedObject(item, true);
    }

    private void setDeselectedObject(ViewContentProtocol.Placeholder obj, boolean reload) {
        if (obj == null) return;

        IndexPath indexPath = indexPathForItem(obj);
        int type = listTypeForListInSection(indexPath.section);
        Set set = selectedSetsInListOfType(type);
        Set selectedObjects = new HashSet<>(set);

        selectedObjects.remove(obj);
        setSelectedObjectsWithSetInListOfType(selectedObjects, type, reload);
    }

    protected void resetSelectedSets() {
        this.selectedSets = new HashMap<>();
    }


    protected void resetSelectedSetsReload() {
        resetSelectedSets();
        selectedIndexPath = null;
        reload();
    }

    protected void resetSelectedSetsInListOfType (int type) {
        setSelectedObjectsWithSetInListOfType(new HashSet(), type, true);
    }

    protected void setAllSelectedSetsInListOfType (int type) {
        List arr = listItemsForListOfType(type);
        setSelectedObjectsWithSetInListOfType(new HashSet<>(arr), type, true);
    }

    protected void setSelectedObjectsWithSetInListOfType (Set selectedObjects, int type) {
        setSelectedObjectsWithSetInListOfType(selectedObjects, type, true);
    }

    protected void setSelectedObjectsWithSetInListOfType (Set selectedObjects, int type, boolean reload) {
        if (!canSelectItemsInListOfType(type)) return;

        if (selectedObjects == null)
            selectedSets.remove(type);
        else
            selectedSets.put(type, selectedObjects);
        if (reload) reload();
    }

    @Override
    public ItemsListProtocol.SelectionActionHandler selectedActionHandler() {
        return selectedActionHandler;
    }

    public void setSelectedActionHandler(ItemsListProtocol.SelectionActionHandler selectedActionHandler) {
        this.selectedActionHandler = selectedActionHandler;
    }

    protected void initSelectedActionHandler() {
        setSelectedActionHandler(new ItemsListProtocol.SelectionActionHandler() {
            @Override
            public ItemsListProtocol.LIST_ITEM_SELECTED_ACTION action(int section) {
                MutableProtocol.FIELD_TYPE type = typeForSection(section);
                return type == MutableProtocol.FIELD_TYPE.LIST ? ItemsListProtocol.LIST_ITEM_SELECTED_ACTION.TRANSITION_TO_DETAIL : ItemsListProtocol.LIST_ITEM_SELECTED_ACTION.NONE;
            }
        });
    }

    private boolean isEmailOrPhoneSectionType(int section) {
        return object().UpdatedObject.isEmailSectionType(section) || object().UpdatedObject.isPhoneSectionType(section);
    }

    @Override
    public int listSectionForListType(int type) {
        for (int i=0; i<numberOfSectionsInTableView(); i++) {
            if (listTypeForListInSection(i) == type) return i;
        }
        return type;
    }

    @Override
    public Map<Integer, UIDatePickerView> dateCellInfoObjects() {
        return dateCellInfoObjects;
    }

    @Override
    public void didHideDatePickerInSection(int section) {
        Date date = dateCellInfoObjects.get(section).info.date;
        object().UpdatedObject.setValueForSectionType(date, section);
        reloadSection(section);
    }

    //endregion

    //region layout
    //TODO: implement others - make this reloadIndexPaths(all) - animated when insert/delete row height changes - it requires registering a cell identifier and caching cells so the ones that are not recreated are reloaded and only constrained
    @Override
    public void reload() {

        int width = view().getFrame().width();
        ArrayList views = new ArrayList();
        UIView content = scrollview.getContentView();
        content.clearAllConstraints();
        content.removeAllSubviews();

        for (int i = 0; i < numberOfSectionsInTableView(); i++) {

            MutableProtocol.FIELD_TYPE type = typeForSection(i);
            int sec = listTypeForListInSection(i);
            boolean canSelect = canSelectSection(i);
            boolean isEmail = isEmailOrPhoneSectionType(i);
            boolean hasAccessory = hasAccessoryForSection(i);
            boolean isEditing = type == MutableProtocol.FIELD_TYPE.LIST && (canAddItemToListOfType(sec) || canDeleteFromListOfType(sec));

            Section view = new Section();
            ArrayList<UIView> cells = new ArrayList();
            Map<Integer, Integer> sizes = new HashMap();

            if (isHeaderSection(i)) {
                view.setHeader(viewForHeaderInSection(i));
                //UIView footer = viewForFooterInSection(i);
            }

            for (int j = 0; j < numberOfRowsInSection(i); j++) {

                IndexPath indexPath = new IndexPath(i, j);
                int height = heightForRowAtIndexPath(indexPath);
                if (height == 0) continue;

                UIView cell = cellForRowAtIndexPath(indexPath);
                cells.add(cell);
                sizes.put(j, height);

                if (cell instanceof UIControlProtocol) {
                    if (canSelect || isEmail)
                        setDidSelectRowAtIndexPath(cell, indexPath);
                }

                if (cell instanceof UIEditingAccessoryProtocol) {
                    if (hasAccessory)
                        setAccessoryForRowAtIndexPath(cell, indexPath);
                    if (isEditing)
                        setEditingForRowAtIndexPath(cell, indexPath);
                }
            }

            int cellsHeight = ArrayUtility.sum(sizes.values());
            int headerHeight = heightForHeaderInSection(i);
            int footerHeight = heightForFooterInSection(i);
            int totalHeight = cellsHeight + headerHeight + footerHeight;

            view.setCellViews(cells, sizes);
            view.constraintLayout(width, headerHeight, footerHeight);
            if (sections.size() <= i)
                sections.add(view);
            else
                sections.set(i, view);
            views.add(view);

            content.addSubview(view);
            content.constraintHeightForView(view, totalHeight);
            content.constraintWidthForView(view, width);
        }

        content.constraintVerticallyAllSides(views, 0, false);
        content.applyConstraints();
        content.requestLayout();
    }

    protected void constraintViews() {
        view().constraintSidesForView(scrollview);
        view().applyConstraints();
    }

    protected void reloadIndexPaths(List<IndexPath> replaceIndexPaths) {
        reload();
    }

    protected void insertRowsAtIndexPaths(List<IndexPath> addIndexPaths) {
        reload();
    }

    protected void removeRowsAtIndexPaths(List<IndexPath> indexPaths) {
        reload();
    }

    protected void reloadSection(int section) {
        reload();
    }

    //endregion
}
