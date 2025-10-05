(ns rogue.demo.ui.settings
  "User settings modal component with ty-tabs"
  (:require [rogue.demo.graphql :as gql]
            [rogue.demo.state :as state]))

;; ============================================================================
;; Event Handlers
;; ============================================================================

(defn on-open-settings
  "Open settings modal and load user data"
  []
  (state/show-settings-modal!)
  (gql/fetch-current-user!))

(defn on-close-settings
  "Close settings modal and discard changes"
  [_event]
  (state/hide-settings-modal!))

(defn on-tab-change
  "Handle tab change event from ty-tabs component"
  [^js event]
  (let [active-id (-> event .-detail .-activeId)]
    (state/set-settings-tab! (keyword active-id))))

(defn on-field-change
  "Handle form field change"
  [field value]
  (let [form-data (state/get-settings-form-data)]
    (state/set-settings-form-data!
      (assoc form-data field value))))

(defn on-cancel
  "Cancel and discard changes"
  []
  (state/hide-settings-modal!))

(defn on-save
  "Validate and save settings"
  []
  (let [form-data (state/get-settings-form-data)
        errors (gql/validate-user-settings form-data)]
    (if (empty? errors)
      (gql/save-user-settings! form-data)
      (state/set-settings-errors! errors))))

;; ============================================================================
;; Tab Content Components
;; ============================================================================

(defn profile-tab
  "Profile settings tab content"
  []
  (let [form-data (state/get-settings-form-data)
        errors (state/get-settings-errors)
        loading? (state/get-settings-loading?)]
    [:div.p-6.space-y-6
     ;; Name field
     [:div
      [:label.ty-text+.block.text-sm.font-medium.mb-2
       "Name"]
      [:ty-input
       {:type "text"
        :value (:name form-data "")
        :disabled loading?
        :placeholder "Enter your name"
        :error (get errors :name)
        :on {:ty-input-change #(on-field-change :name (-> % .-detail .-value))}}]]

     ;; Email field
     [:div
      [:label.ty-text+.block.text-sm.font-medium.mb-2
       "Email"]
      [:ty-input
       {:type "email"
        :value (:email form-data "")
        :disabled loading?
        :placeholder "your.email@example.com"
        :error (get errors :email)
        :on {:ty-input-change #(on-field-change :email (-> % .-detail .-value))}}]]

     ;; Phone field
     [:div
      [:label.ty-text+.block.text-sm.font-medium.mb-2
       "Phone Number"
       [:span.ty-text-.text-xs.ml-2 "(optional)"]]
      [:ty-input
       {:type "tel"
        :value (:phone_number form-data "")
        :disabled loading?
        :placeholder "+1 (555) 123-4567"
        :error (get errors :phone_number)
        :on {:ty-input-change #(on-field-change :phone_number (-> % .-detail .-value))}}]]]))

(defn security-tab
  "Security settings tab content"
  []
  [:div.p-6
   [:div.ty-bg-warning-.border.ty-border-warning.rounded-lg.p-4
    [:div.flex.items-start.gap-3
     [:ty-icon.ty-text-warning++.mt-0.5
      {:name "alert-circle"
       :size "sm"}]
     [:div
      [:h4.ty-text-warning++.font-semibold.mb-1 "Coming Soon"]
      [:p.ty-text-warning.text-sm
       "Password change and security settings will be available in the next update."]]]]])

(defn preferences-tab
  "Preferences settings tab content"
  []
  [:div.p-6
   [:div.ty-bg-info-.border.ty-border-info.rounded-lg.p-4
    [:div.flex.items-start.gap-3
     [:ty-icon.ty-text-info++.mt-0.5
      {:name "info"
       :size "sm"}]
     [:div
      [:h4.ty-text-info++.font-semibold.mb-1 "Coming Soon"]
      [:p.ty-text-info.text-sm
       "Theme, language, and notification preferences will be available in the next update."]]]]])

;; ============================================================================
;; Main Modal Component
;; ============================================================================

(defn modal-content
  "Main modal content with ty-tabs component"
  []
  (let [active-tab (or (state/get-settings-active-tab) :profile)
        loading? (state/get-settings-loading?)
        success (state/get-settings-success)]
    [:div.ty-floating.rounded-lg.w-full.max-w-3xl
     ;; Header
     [:div.flex.items-center.justify-between.p-6.border-b.ty-border-
      [:h2.ty-text++.text-xl.font-bold "User Settings"]
      [:button.ty-text-.hover:ty-text.transition-colors
       {:on {:click #(on-close-settings nil)}}
       [:ty-icon {:name "x"
                  :size "md"}]]]

     ;; Success message
     (when success
       [:div.mx-6.mt-4.ty-bg-success-.border.ty-border-success.rounded-lg.p-4
        [:div.flex.items-center.gap-2
         [:ty-icon.ty-text-success++
          {:name "check-circle"
           :size "sm"}]
         [:span.ty-text-success.font-medium success]]])

     ;; ty-tabs component
     [:div.px-6.py-4
      [:ty-tabs
       {:width "400px"
        :height "500px"
        :active (name active-tab)
        :on {:ty-tab-change on-tab-change}}

       ;; Rich tab labels with icons
       [:span {:slot "label-profile"
               :class "flex items-center gap-2"}
        [:ty-icon {:name "user"
                   :size "sm"}]
        "Profile"]

       [:ty-tab {:id "profile"}
        (profile-tab)]

       [:span {:slot "label-security"
               :class "flex items-center gap-2"}
        [:ty-icon {:name "lock"
                   :size "sm"}]
        "Security"]
       [:ty-tab {:id "security"}
        (security-tab)]

       [:span {:slot "label-preferences"
               :class "flex items-center gap-2"}
        [:ty-icon {:name "settings"
                   :size "sm"}]
        "Preferences"]
       [:ty-tab {:id "preferences"}
        (preferences-tab)]]]

     ;; Footer buttons
     [:div.flex.items-center.justify-end.gap-3.p-6.border-t.ty-border-
      [:ty-button
       {:flavor "neutral"
        :disabled loading?
        :on {:click on-cancel}}
       "Cancel"]
      [:ty-button
       {:flavor "primary"
        :disabled loading?
        :on {:click on-save}}
       (if loading? "Saving..." "Save Changes")]]]))

(defn settings-modal
  "User settings modal component using ty-modal"
  []
  (let [show? (state/get-settings-modal-open?)]
    [:ty-modal
     {:open show?
      :on {:ty-modal-close on-close-settings}}
     (modal-content)]))
