(ns rogue.demo.ui.user-settings
  "User settings modal component with ty-tabs.
   
   This is a PURE UI namespace - all state and backend logic
   is in rogue.demo.user-settings namespace."
  (:require
   [rogue.demo.state :as state]
   [rogue.demo.state.auth :as auth]
   [rogue.demo.state.user-settings :as settings]))

;; ============================================================================
;; Event Handlers (delegates to settings namespace)
;; ============================================================================

(defn on-open-settings
  "Open settings modal and load user data"
  []
  (let [user (state/read :rogue.demo.state.auth/user)]
    (state/write ::settings/modal-open? {:open? true})
    (settings/init!)))

(defn on-close-settings
  "Close settings modal and discard changes"
  []
  (state/write ::settings/modal-open? {:open? false})
  (settings/reset-state!))

;; ============================================================================
;; Tab Content Components
;; ============================================================================

(defn profile-tab
  "Profile settings tab content - username and person info"
  []
  (let [{form-data :data
         :keys [errors touched saving?]} (state/read ::settings/profile-form)
        loading? (state/read ::settings/loading?)]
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
          :on {:input (settings/handle-profile-field-change :username)}}]]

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
          :on {:change (settings/handle-profile-field-change :email)}}]]

       ;; Given Name (Person Info)
       [:div
        [:label.ty-text+.block.text-sm.font-medium.mb-2
         "First Name"]
        [:ty-input
         {:type "text"
          :value (:given_name form-data "")
          :disabled (or loading? saving?)
          :placeholder "John"
          :on {:input (settings/handle-profile-field-change :given_name)}}]]

       ;; Family Name (Person Info)
       [:div
        [:label.ty-text+.block.text-sm.font-medium.mb-2
         "Last Name"]
        [:ty-input
         {:type "text"
          :value (:family_name form-data "")
          :disabled (or loading? saving?)
          :placeholder "Doe"
          :on {:input (settings/handle-profile-field-change :family_name)}}]]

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
          :on {:input (settings/handle-profile-field-change :phone_number)}}]]]

      ;; Password section - separated with border
      [:div.border-t.ty-border-.pt-6.mt-6
       [:div.flex.flex-col.gap-2
        [:div
         [:h3.ty-text+.font-semibold.mb-1 "Password"]
         [:p.ty-text-.text-sm "Update your password to keep your account secure"]]
        [:ty-button
         {:flavor "secondary"
          :wide "true"
          :on {:click (fn [_] (state/write ::settings/password-modal-open? {:open? true}))}}
         [:ty-icon {:name "lock"
                    :slot "start"
                    :size "sm"}]
         "Change Password"]]]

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
  (let [{:keys [roles groups]
         :as user} (state/read ::settings/user)
        roles (:roles user)
        groups (:groups user)
        loading? (state/read ::settings/loading?)]
    [:div.p-6

     (if loading?
       ;; Loading state
       [:div.text-center.py-12
        [:div.ty-text-.text-sm "Loading..."]]

       ;; Loaded state
       [:div.max-w-5xl.mx-auto.space-y-6
        ;; Two column layout for roles and groups
        [:div.grid.grid-cols-1.gap-4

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
               [:div.ty-floating.p-4.rounded-lg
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
               [:div.ty-floating.p-4.rounded-lg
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
        [:div.ty-bg-info-.border.ty-border-info.rounded-lg.p-4.ty-floating
         [:div.flex.items-start.gap-3
          [:ty-icon.ty-text-info++.mt-0.5
           {:name "info"
            :size "sm"}]
          [:div
           [:h4.ty-text-info++.font-semibold.mb-1 "Read Only"]
           [:p.ty-text-info.text-sm
            "Roles and groups are managed by administrators. Contact your admin to request changes."]]]]])]))

(defn security-tab
  "Security tab content - placeholder for future security features"
  []
  [:div.p-6
   [:div.max-w-4xl.mx-auto
    [:div.ty-bg-neutral.rounded-lg.p-12.text-center
     [:ty-icon.ty-text-.mx-auto.mb-4
      {:name "shield"
       :size "xl"}]
     [:h3.ty-text+.text-lg.font-semibold.mb-2 "Security Features"]
     [:p.ty-text-.text-sm.mb-6
      "Advanced security features coming soon!"]
     [:div.ty-text-.text-sm.space-y-2
      [:p "Future features will include:"]
      [:ul.list-disc.list-inside.space-y-1
       [:li "Two-factor authentication"]
       [:li "Active session management"]
       [:li "Login history"]
       [:li "Connected devices"]
       [:li "API keys and tokens"]]]]]])

;; ============================================================================
;; Main Modal Component
;; ============================================================================

;; ============================================================================
;; Password Change Modal Component
;; ============================================================================

;; ============================================================================
;; Password Change Modal Component
;; ============================================================================

(defn requirement-row
  "Individual password requirement row with checkmark/error state"
  [{:keys [text ok? error?]}]
  [:div.flex.items-center.gap-2.py-1.text-xs
   [:ty-icon
    {:name (cond ok? "check-circle" error? "x-circle" :else "circle")
     :size "sm"
     :class (cond
              ok? "ty-text-success"
              error? "ty-text-danger"
              :else "ty-text-")}]
   [:span
    {:class (cond
              ok? "ty-text-success text-sm"
              error? "ty-text-danger text-sm"
              :else "ty-text- text-sm")}
    text]])

(defn password-requirements-list
  "Real-time password requirements checklist with visual feedback - always visible"
  []
  (let [{form-data :data} (state/read ::settings/password-form)
        {:keys [new_password confirm_password]} form-data
        has-content? (not-empty new_password)]
    [:div.border.ty-border.rounded-lg.p-4.mt-8
     [:h4.ty-text+.font-semibold.text-sm.mb-2 "Password Requirements"]
     (requirement-row {:text "Minimum 8 characters"
                       :ok? (settings/has-min-length? new_password)
                       :error? (and has-content? (not (settings/has-min-length? new_password)))})
     (requirement-row {:text "At least 1 uppercase letter"
                       :ok? (settings/has-uppercase? new_password)
                       :error? (and has-content? (not (settings/has-uppercase? new_password)))})
     (requirement-row {:text "At least 1 number"
                       :ok? (settings/has-digit? new_password)
                       :error? (and has-content? (not (settings/has-digit? new_password)))})
     (requirement-row {:text "Passwords must match"
                       :ok? (settings/passwords-match? new_password confirm_password)
                       :error? (and (not-empty confirm_password)
                                    (not (settings/passwords-match? new_password confirm_password)))})]))

(defn password-modal-content
  "Password change modal content"
  []
  (let [{:keys [touched saving? success?]
         form-data :data} (state/read ::settings/password-form)]
    [:div.ty-floating.rounded-lg.max-w-md
     {:style {:width "360px"}}
     ;; Header
     [:div.flex.items-center.justify-between.p-6.border-b.ty-border-
      [:div.flex.items-center.gap-2
       [:ty-icon.ty-text-primary
        {:name "lock"
         :size "md"}]
       [:h2.ty-text++.text-xl.font-bold "Change Password"]]
      [:button.ty-text-.hover:ty-text.rounded.p-1
       {:on {:click (fn [_] (state/write ::settings/password-modal-open? {:open? false}))}}
       [:ty-icon {:name "x"
                  :size "sm"}]]]

     ;; Success message
     (when success?
       [:div.mx-6.mt-4.ty-bg-success-.border.ty-border-success.rounded-lg.p-4
        [:div.flex.items-center.gap-2
         [:ty-icon.ty-text-success++
          {:name "check-circle"
           :size "sm"}]
         [:span.ty-text-success.font-medium
          "Password changed successfully!"]]])

     ;; Form content
     [:div.p-6
      [:div.space-y-4

       ;; New Password
       [:div
        [:label.ty-text+.block.text-sm.font-medium.mb-2
         "New Password"]
        [:ty-input
         {:type "password"
          :value (:new_password form-data "")
          :disabled saving?
          :placeholder "Enter new password"
          :on {:input (settings/handle-password-field-change :new_password)}}]]

       ;; Confirm Password
       [:div
        [:label.ty-text+.block.text-sm.font-medium.mb-2
         "Confirm Password"]
        [:ty-input
         {:type "password"
          :value (:confirm_password form-data "")
          :disabled saving?
          :placeholder "Confirm new password"
          :on {:input (settings/handle-password-field-change :confirm_password)}}]]]

      ;; Password Requirements Checklist (always visible)
      (password-requirements-list)]

     ;; Footer with action buttons
     [:div.flex.items-center.justify-end.gap-3.p-6.border-t.ty-border-
      [:ty-button
       {:flavor "neutral"
        :disabled saving?
        :on {:click #(state/write ::settings/password-modal-open? {:open? false})}}
       "Cancel"]
      [:ty-button
       {:disabled (or saving? (not (settings/password-requirements-met? form-data)))
        :on {:click settings/handle-password-submit}}
       (if saving? "Changing..." "Change Password")]]]))

(defn password-modal
  "Password change modal component using ty-modal"
  []
  (when (state/read ::settings/password-modal-open?)
    [:ty-modal
     {:open true
      :on {:close #(state/write ::settings/password-modal-open? {:open? false})}}
     (password-modal-content)]))

;; ============================================================================
;; Main Modal Component
;; ============================================================================

(defn modal-footer
  "Modal footer with Save and Cancel buttons"
  []
  (let [active-tab (state/read ::settings/current-tab)
        profile-saving? (:saving? (state/read ::settings/profile-form))]
    [:div.flex.items-center.justify-end.gap-3.py-6.px-12.border-t.ty-border-.flex-shrink-0

      ;; Save button - only on Profile tab
     (when (= active-tab "profile")
       [:ty-button
        {:disabled profile-saving?
         :on {:click (fn [e]
                       (.preventDefault e)
                       (settings/handle-profile-submit e))}}
        (if profile-saving? "Saving..." "Save Profile")])

      ;; Cancel button - always visible
     [:ty-button
      {:flavor "neutral"
       :disabled profile-saving?
       :on {:click on-close-settings}}
      "Cancel"]]))

(defn modal-content
  "Main modal content with ty-tabs component"
  []
  (let [active-tab (state/read ::settings/current-tab)
        loading? (state/read ::settings/loading?)
        profile-success? (:success? (state/read ::settings/profile-form))]
    [:div.ty-elevated.rounded-lg.w-full.max-w-5xl.flex.flex-col
     {:style {:max-height "90vh"}}
     ;; Header - no close button
     [:div.flex.items-center.p-6.border-b.ty-border-.flex-shrink-0
      [:h2.ty-text++.text-xl.font-bold "User Settings"]]

     ;; Success messages
     (when profile-success?
       [:div.mx-6.mt-4.ty-bg-success-.border.ty-border-success.rounded-lg.p-4.flex-shrink-0
        [:div.flex.items-center.gap-2
         [:ty-icon.ty-text-success++
          {:name "check-circle"
           :size "sm"}]
         [:span.ty-text-success.font-medium
          "Profile updated successfully!"]]])

     ;; ty-tabs component
     [:div.px-6.py-4.flex-1.min-h-0
      [:ty-tabs
       {:width "500px"
        :height "450px"
        :active (or active-tab "profile")
        :on {:ty-tab-change settings/handle-tab-change}}

       ;; Rich tab labels with icons
       [:span.flex.items-center.gap-2
        {:slot "label-profile"}
        [:ty-icon {:name "user"
                   :size "sm"}]
        "Profile"]

       [:span.flex.items-center.gap-2
        {:slot "label-roles"}
        [:ty-icon {:name "shield"
                   :size "sm"}]
        "Roles & Groups"]

       [:span.flex.items-center.gap-2
        {:slot "label-security"}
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
  (let [show? (state/read ::settings/modal-open?)]
    (when show?
      (list
        ;; Main settings modal
       [:ty-modal
        {:open true
         :on {:close (fn [_] (on-close-settings))}}
        (modal-content)]

        ;; Password change modal (nested)
       (password-modal)))))

