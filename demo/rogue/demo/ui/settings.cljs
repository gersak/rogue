(ns rogue.demo.ui.settings
  "User settings modal component with ty-tabs.
   
   This is a PURE UI namespace - all state and backend logic
   is in rogue.demo.user-settings namespace."
  (:require [rogue.demo.app :as app]
            [rogue.demo.auth :as auth]
            [rogue.demo.user-settings :as settings]))

;; ============================================================================
;; Event Handlers (delegates to settings namespace)
;; ============================================================================

(defn on-open-settings
  "Open settings modal and load user data"
  []
  (let [user (auth/get-user)
        token (auth/get-token)]
    (swap! app/state assoc-in [:settings :show-modal] true)
    (settings/init! (:euuid user) token)))

(defn on-close-settings
  "Close settings modal and discard changes"
  []
  (swap! app/state assoc-in [:settings :show-modal] false)
  (settings/reset-state!))

;; ============================================================================
;; Tab Content Components
;; ============================================================================

(defn profile-tab
  "Profile settings tab content - username and person info"
  []
  (let [form-data (:data (settings/get-profile-form))
        errors (:errors (settings/get-profile-form))
        touched (:touched (settings/get-profile-form))
        loading? (settings/loading?)
        saving? (:saving? (settings/get-profile-form))]
    [:div.p-6

     ;; Constrained width container
     [:div.max-w-4xl.mx-auto.space-y-6

      ;; Two-column grid for form fields
      [:div.grid.grid-cols-2.gap-4

       ;; Username field (User.name - unique)
       [:div
        [:label.ty-text+.block.text-sm.font-medium.mb-2
         "Username"
         [:span.ty-text-.text-xs.ml-2 "(unique)"]]
        [:ty-input
         {:type "text"
          :value (:username form-data "")
          :disabled (or loading? saving?)
          :placeholder "johndoe"
          :error (when (touched :username) (get errors :username))
          :on {:ty-input-change (settings/handle-profile-field-change :username)}}]]

       ;; Email (Person Info)
       [:div
        [:label.ty-text+.block.text-sm.font-medium.mb-2
         "Email"]
        [:ty-input
         {:type "email"
          :value (:email form-data "")
          :disabled (or loading? saving?)
          :placeholder "john.doe@example.com"
          :error (when (touched :email) (get errors :email))
          :on {:ty-input-change (settings/handle-profile-field-change :email)}}]]

       ;; Given Name (Person Info)
       [:div
        [:label.ty-text+.block.text-sm.font-medium.mb-2
         "First Name"]
        [:ty-input
         {:type "text"
          :value (:given_name form-data "")
          :disabled (or loading? saving?)
          :placeholder "John"
          :on {:ty-input-change (settings/handle-profile-field-change :given_name)}}]]

       ;; Family Name (Person Info)
       [:div
        [:label.ty-text+.block.text-sm.font-medium.mb-2
         "Last Name"]
        [:ty-input
         {:type "text"
          :value (:family_name form-data "")
          :disabled (or loading? saving?)
          :placeholder "Doe"
          :on {:ty-input-change (settings/handle-profile-field-change :family_name)}}]]

       ;; Phone Number (Person Info) - spans both columns
       [:div.col-span-2
        [:label.ty-text+.block.text-sm.font-medium.mb-2
         "Phone Number"
         [:span.ty-text-.text-xs.ml-2 "(optional)"]]
        [:ty-input
         {:type "tel"
          :value (:phone_number form-data "")
          :disabled (or loading? saving?)
          :placeholder "+1 (555) 123-4567"
          :on {:ty-input-change (settings/handle-profile-field-change :phone_number)}}]]]

      ;; General error (if any)
      (when-let [error (get errors :general)]
        [:div.ty-bg-danger-.border.ty-border-danger.rounded-lg.p-4
         [:div.flex.items-start.gap-3
          [:ty-icon.ty-text-danger++.mt-0.5
           {:name "alert-circle"
            :size "sm"}]
          [:p.ty-text-danger.text-sm error]]])]]))

(defn roles-groups-tab
  "Roles & Groups tab content - read-only display"
  []
  (let [user (settings/get-user)
        roles (:roles user)
        groups (:groups user)
        loading? (settings/loading?)]
    [:div.p-6

     (if loading?
       ;; Loading state
       [:div.text-center.py-12
        [:div.ty-text-.text-sm "Loading..."]]

       ;; Loaded state
       [:div.max-w-5xl.mx-auto.space-y-6
        ;; Two column layout for roles and groups
        [:div.grid.grid-cols-2.gap-4

         ;; Roles Section
         [:div
          [:h3.ty-text++.text-lg.font-semibold.mb-4.flex.items-center.gap-2
           [:ty-icon {:name "shield"
                      :size "sm"}]
           "User Roles"]
          (if (seq roles)
            [:div.space-y-2
             (for [role roles]
               ^{:key (:euuid role)}
               [:div.ty-elevated.p-4.rounded-lg
                [:div.flex.items-start.gap-3
                 [:ty-icon.ty-text-primary
                  {:name "award"
                   :size "md"}]
                 [:div.flex-1
                  [:h4.ty-text+.font-medium (:name role)]
                  (when-let [desc (:description role)]
                    [:p.ty-text-.text-sm.mt-1 desc])]
                 [:div
                  (if (:active role)
                    [:span.ty-bg-success-.ty-text-success.px-2.py-1.rounded.text-xs.font-medium
                     "Active"]
                    [:span.ty-bg-neutral.ty-text-.px-2.py-1.rounded.text-xs.font-medium
                     "Inactive"])]]])]
            [:div.ty-bg-neutral.rounded-lg.p-6.text-center
             [:ty-icon.ty-text-.mx-auto.mb-2
              {:name "shield-off"
               :size "lg"}]
             [:p.ty-text-.text-sm "No roles assigned"]])]

         ;; Groups Section
         [:div
          [:h3.ty-text++.text-lg.font-semibold.mb-4.flex.items-center.gap-2
           [:ty-icon {:name "users"
                      :size "sm"}]
           "User Groups"]
          (if (seq groups)
            [:div.space-y-2
             (for [group groups]
               ^{:key (:euuid group)}
               [:div.ty-elevated.p-4.rounded-lg
                [:div.flex.items-start.gap-3
                 [:ty-icon.ty-text-primary
                  {:name "users"
                   :size "md"}]
                 [:div.flex-1
                  [:h4.ty-text+.font-medium (:name group)]
                  (when-let [desc (:description group)]
                    [:p.ty-text-.text-sm.mt-1 desc])]
                 [:div
                  (if (:active group)
                    [:span.ty-bg-success-.ty-text-success.px-2.py-1.rounded.text-xs.font-medium
                     "Active"]
                    [:span.ty-bg-neutral.ty-text-.px-2.py-1.rounded.text-xs.font-medium
                     "Inactive"])]]])]
            [:div.ty-bg-neutral.rounded-lg.p-6.text-center
             [:ty-icon.ty-text-.mx-auto.mb-2
              {:name "user-x"
               :size "lg"}]
             [:p.ty-text-.text-sm "No groups assigned"]])]]

        ;; Info message - spans full width below
        [:div.ty-bg-info-.border.ty-border-info.rounded-lg.p-4
         [:div.flex.items-start.gap-3
          [:ty-icon.ty-text-info++.mt-0.5
           {:name "info"
            :size "sm"}]
          [:div
           [:h4.ty-text-info++.font-semibold.mb-1 "Read Only"]
           [:p.ty-text-info.text-sm
            "Roles and groups are managed by administrators. Contact your admin to request changes."]]]]])]))

(defn security-tab
  "Security tab content - password change"
  []
  (let [form-data (:data (settings/get-password-form))
        errors (:errors (settings/get-password-form))
        touched (:touched (settings/get-password-form))
        saving? (:saving? (settings/get-password-form))]
    [:div.p-6

     ;; Constrained width container - centered
     [:div.max-w-2xl.mx-auto.space-y-6

      ;; Password fields in single column (better UX for security)
      [:div.space-y-4

       ;; Current Password
       [:div
        [:label.ty-text+.block.text-sm.font-medium.mb-2
         "Current Password"]
        [:ty-input
         {:type "password"
          :value (:current_password form-data "")
          :disabled saving?
          :placeholder "Enter current password"
          :error (when (touched :current_password) (get errors :current_password))
          :on {:ty-input-change (settings/handle-password-field-change :current_password)}}]]

       ;; New Password
       [:div
        [:label.ty-text+.block.text-sm.font-medium.mb-2
         "New Password"
         [:span.ty-text-.text-xs.ml-2 "(minimum 8 characters)"]]
        [:ty-input
         {:type "password"
          :value (:new_password form-data "")
          :disabled saving?
          :placeholder "Enter new password"
          :error (when (touched :new_password) (get errors :new_password))
          :on {:ty-input-change (settings/handle-password-field-change :new_password)}}]]

       ;; Confirm Password
       [:div
        [:label.ty-text+.block.text-sm.font-medium.mb-2
         "Confirm Password"]
        [:ty-input
         {:type "password"
          :value (:confirm_password form-data "")
          :disabled saving?
          :placeholder "Confirm new password"
          :error (when (touched :confirm_password) (get errors :confirm_password))
          :on {:ty-input-change (settings/handle-password-field-change :confirm_password)}}]]]

      ;; Security tips
      [:div.ty-bg-warning-.border.ty-border-warning.rounded-lg.p-4
       [:div.flex.items-start.gap-3
        [:ty-icon.ty-text-warning++.mt-0.5
         {:name "alert-triangle"
          :size "sm"}]
        [:div
         [:h4.ty-text-warning++.font-semibold.mb-2 "Password Guidelines"]
         [:ul.ty-text-warning.text-sm.space-y-1.list-disc.list-inside
          [:li "Use at least 8 characters"]
          [:li "Include uppercase and lowercase letters"]
          [:li "Add numbers and special characters"]
          [:li "Don't reuse passwords from other accounts"]]]]]]]))

;; ============================================================================
;; Main Modal Component
;; ============================================================================

(defn modal-footer
  "Modal footer with Save and Cancel buttons"
  []
  (let [active-tab (settings/get-current-tab)
        profile-saving? (:saving? (settings/get-profile-form))
        password-saving? (:saving? (settings/get-password-form))
        token (auth/get-token)]
    [:div.flex.items-center.justify-end.gap-3.p-6.border-t.ty-border-.flex-shrink-0

     ;; Cancel button - always visible
     [:ty-button
      {:flavor "neutral"
       :disabled (or profile-saving? password-saving?)
       :on {:click on-close-settings}}
      "Cancel"]

     ;; Save button - only on Profile and Security tabs
     (when (or (= active-tab "profile") (= active-tab "security"))
       [:ty-button
        {:flavor "primary"
         :disabled (or profile-saving? password-saving?)
         :on {:click (fn [e]
                       (.preventDefault e)
                       (if (= active-tab "profile")
                         ((settings/handle-profile-submit token) e)
                         ((settings/handle-password-submit token) e)))}}
        (cond
          profile-saving? "Saving..."
          password-saving? "Changing..."
          (= active-tab "profile") "Save Profile"
          (= active-tab "security") "Change Password")])]))

(defn modal-content
  "Main modal content with ty-tabs component"
  []
  (let [active-tab (settings/get-current-tab)
        loading? (settings/loading?)
        profile-success? (:success? (settings/get-profile-form))
        password-success? (:success? (settings/get-password-form))]
    [:div {:class "ty-floating rounded-lg w-full max-w-5xl flex flex-col"
           :style {:max-height "90vh"}}
     ;; Header - no close button
     [:div.flex.items-center.p-6.border-b.ty-border-.flex-shrink-0
      [:h2.ty-text++.text-xl.font-bold "User Settings"]]

     ;; Success messages
     (when (or profile-success? password-success?)
       [:div.mx-6.mt-4.ty-bg-success-.border.ty-border-success.rounded-lg.p-4.flex-shrink-0
        [:div.flex.items-center.gap-2
         [:ty-icon.ty-text-success++
          {:name "check-circle"
           :size "sm"}]
         [:span.ty-text-success.font-medium
          (cond
            profile-success? "Profile updated successfully!"
            password-success? "Password changed successfully!")]]])

     ;; ty-tabs component
     [:div.px-6.py-4.flex-1.min-h-0
      [:ty-tabs
       {:width "500px"
        :height "450px"
        :active (or active-tab "profile")
        :on {:ty-tab-change settings/handle-tab-change}}

       ;; Rich tab labels with icons
       [:span {:slot "label-profile"
               :class "flex items-center gap-2"}
        [:ty-icon {:name "user"
                   :size "sm"}]
        "Profile"]

       [:span {:slot "label-roles"
               :class "flex items-center gap-2"}
        [:ty-icon {:name "shield"
                   :size "sm"}]
        "Roles & Groups"]

       [:span {:slot "label-security"
               :class "flex items-center gap-2"}
        [:ty-icon {:name "lock"
                   :size "sm"}]
        "Security"]

       ;; Tab panels
       [:ty-tab {:id "profile"}
        (if loading?
          [:div.p-6.text-center.py-12
           [:div.ty-text-.text-sm "Loading user data..."]]
          (profile-tab))]

       [:ty-tab {:id "roles"}
        (roles-groups-tab)]

       [:ty-tab {:id "security"}
        (security-tab)]]]

     ;; Footer with action buttons
     (modal-footer)]))

(defn settings-modal
  "User settings modal component using ty-modal"
  []
  (let [show? (get-in @app/state [:settings :show-modal])]
    (when show?
      [:ty-modal
       {:open true
        :on {:ty-modal-close (fn [_] (on-close-settings))}
        :replicant/on-mount (fn [_]
                              (.log js/console "RENDERING SETTINGS MODALLLLLL")
                              #_(settings/init!))}
       (modal-content)])))
