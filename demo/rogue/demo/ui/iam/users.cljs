(ns rogue.demo.ui.iam.users
  "IAM Users management UI component"
  (:require [rogue.demo.state :as state]
            [rogue.demo.state.iam.users :as iam-users]
            [rogue.demo.ui.avatar :as avatar]
            [rogue.graphql :as graphql]
            [rogue.transport :as transport]
            [cljs.core.async :refer [go <!]]))

;; ============================================================================
;; Validation
;; ============================================================================

(defn validate-username [username]
  (cond
    (empty? username) "Username is required"
    (< (count username) 3) "Username must be at least 3 characters"
    (not (re-matches #"^[a-zA-Z0-9_.-]+$" username))
    "Username can only contain letters, numbers, dots, dashes, and underscores"
    :else nil))

(defn validate-email [email]
  (when (and (seq email)
             (not (re-matches #"^[^\s@]+@[^\s@]+\.[^\s@]+$" email)))
    "Invalid email format"))

(defn validate-form [form-data]
  (into {}
        (filter second
                {:username (validate-username (:username form-data))
                 :email (validate-email (:email form-data))})))

;; ============================================================================
;; Event Handlers
;; ============================================================================

(defn handle-field-change [field]
  (fn [event]
    (let [value (-> event .-detail .-value)]
      (state/write ::iam-users/edit-form
                   {:update-fn
                    (fn [form]
                      (-> form
                          (assoc-in [:data field] value)
                          (update :touched conj field)))})

      ;; Validate field
      (let [validation-fn (case field
                            :username validate-username
                            :email validate-email
                            (constantly nil))
            error (validation-fn value)]
        (if error
          (state/write ::iam-users/edit-form {:update-fn #(assoc-in % [:errors field] error)})
          (state/write ::iam-users/edit-form {:update-fn #(update % :errors dissoc field)}))))))

(defn handle-active-toggle [event]
  (let [checked (-> event .-detail .-checked)]
    (state/write ::iam-users/edit-form
                 {:update-fn
                  (fn [form]
                    (-> form
                        (assoc-in [:data :active] checked)
                        (update :touched conj :active)))})))

(defn save-user!
  "Save user changes via GraphQL mutation"
  []
  (state/write ::iam-users/edit-form {:update-fn #(assoc % :saving? true)})
  (go
    (let [selected-user (state/read ::iam-users/selected-user)
          {form-data :data} (state/read ::iam-users/edit-form)
          user-mutation (graphql/mutations
                         [{:mutation :stackUser
                           :variables {:data
                                       {:euuid (:euuid selected-user)
                                        :name (:username form-data)
                                        :active (:active form-data)
                                        :person_info {:given_name (:given_name form-data)
                                                      :family_name (:family_name form-data)
                                                      :email (:email form-data)
                                                      :phone_number (:phone_number form-data)}}}
                           :types {:data :UserInput}
                           :selection {:euuid nil
                                       :name nil}}])
          response (<! (transport/mutate! user-mutation))]
      (if-not (instance? js/Error response)
        (do
          (state/write ::iam-users/edit-form {:update-fn #(assoc % :saving? false)})
          (iam-users/close-user-modal!)
          ;; Refresh the users list
          (iam-users/init!))
        (do
          (state/write ::iam-users/edit-form {:update-fn #(assoc % :saving? false)})
          (state/write ::iam-users/edit-form {:update-fn #(assoc-in % [:errors :general] "Failed to update user")}))))))

(defn handle-submit [event]
  (.preventDefault event)
  (let [{:keys [data]} (state/read ::iam-users/edit-form)
        errors (validate-form data)]
    (if (empty? errors)
      (save-user!)
      (state/write ::iam-users/edit-form {:update-fn #(assoc % :errors errors)}))))

;; ============================================================================
;; Helper Components
;; ============================================================================

(defn role-tag
  "Render a role tag with shield icon"
  [role-name]
  [:ty-tag
   {:size "sm"}
   [:ty-icon {:name "shield"
              :slot "start"}]
   role-name])

(defn group-tag
  "Render a group tag with users icon"
  [group-name]
  [:ty-tag
   {:size "sm"}
   [:ty-icon {:name "users"
              :slot "start"}]
   group-name])

(defn status-badge
  "Render active/inactive status badge"
  [active?]
  (if active?
    [:span.inline-flex.items-center.gap-1.px-2.py-1.rounded-full.bg-green-50.text-green-700.text-xs
     [:span.w-1.5.h-1.5.rounded-full.bg-green-500]
     "Active"]
    [:span.inline-flex.items-center.gap-1.px-2.py-1.rounded-full.ty-bg-.ty-text-.text-xs
     [:span.w-1.5.h-1.5.rounded-full.ty-bg-]
     "Inactive"]))

;; ============================================================================
;; Edit User Modal
;; ============================================================================

(defn edit-modal-content
  "Edit user modal content"
  []
  (let [{form-data :data
         :keys [errors touched saving?]} (state/read ::iam-users/edit-form)
        selected-user (state/read ::iam-users/selected-user)]
    [:div.ty-elevated.rounded-lg.max-w-2xl
     {:style {:width "600px"}}

     ;; Header
     [:div.flex.items-center.justify-between.p-6.border-b.ty-border-
      [:div.flex.items-center.gap-2
       [:ty-icon.ty-text-primary
        {:name "user-cog"
         :size "md"}]
       [:h2.ty-text++.text-xl.font-bold "Edit User"]]
      [:button.ty-text-.hover:ty-text.rounded.p-1
       {:on {:click #(iam-users/close-user-modal!)}}
       [:ty-icon {:name "x"
                  :size "sm"}]]]

     ;; Form content
     [:div.p-6
      [:div.space-y-4

       ;; Two-column grid for form fields
       [:div.grid.grid-cols-2.gap-4

        ;; Username
        [:div
         [:label.ty-text+.block.text-sm.font-medium.mb-2
          "Username"
          [:span.ty-text-.text-xs.ml-2 "(unique)"]]
         [:ty-input
          {:type "text"
           :value (:username form-data "")
           :disabled saving?
           :placeholder "johndoe"
           :error (when (touched :username) (get errors :username))
           :on {:input (handle-field-change :username)}}]]

        ;; Email
        [:div
         [:label.ty-text+.block.text-sm.font-medium.mb-2
          "Email"]
         [:ty-input
          {:type "email"
           :value (:email form-data "")
           :disabled saving?
           :placeholder "john.doe@example.com"
           :error (when (touched :email) (get errors :email))
           :on {:input (handle-field-change :email)}}]]

        ;; Given Name
        [:div
         [:label.ty-text+.block.text-sm.font-medium.mb-2
          "First Name"]
         [:ty-input
          {:type "text"
           :value (:given_name form-data "")
           :disabled saving?
           :placeholder "John"
           :on {:input (handle-field-change :given_name)}}]]

        ;; Family Name
        [:div
         [:label.ty-text+.block.text-sm.font-medium.mb-2
          "Last Name"]
         [:ty-input
          {:type "text"
           :value (:family_name form-data "")
           :disabled saving?
           :placeholder "Doe"
           :on {:input (handle-field-change :family_name)}}]]

        ;; Phone Number - spans both columns
        [:div.col-span-2
         [:label.ty-text+.block.text-sm.font-medium.mb-2
          "Phone Number"
          [:span.ty-text-.text-xs.ml-2 "(optional)"]]
         [:ty-input
          {:type "tel"
           :value (:phone_number form-data "")
           :disabled saving?
           :placeholder "+1 (555) 123-4567"
           :on {:input (handle-field-change :phone_number)}}]]]

       ;; Active status toggle
       [:div.flex.items-center.gap-3.pt-2
        [:ty-switch
         {:checked (:active form-data false)
          :disabled saving?
          :on {:change handle-active-toggle}}]
        [:label.ty-text+.text-sm.font-medium
         "Active User"]]

       ;; General error (if any)
       (when-let [error (get errors :general)]
         [:div.ty-bg-danger-.border.ty-border-danger.rounded-lg.p-4
          [:div.flex.items-start.gap-3
           [:ty-icon.ty-text-danger++.mt-0.5
            {:name "alert-circle"
             :size "sm"}]
           [:p.ty-text-danger.text-sm error]]])]]

     ;; Footer with action buttons
     [:div.flex.items-center.justify-end.gap-3.p-6.border-t.ty-border-
      [:ty-button
       {:flavor "neutral"
        :disabled saving?
        :on {:click #(iam-users/close-user-modal!)}}
       "Cancel"]
      [:ty-button
       {:disabled saving?
        :on {:click handle-submit}}
       (if saving? "Saving..." "Save Changes")]]]))

(defn edit-modal
  "Edit user modal component using ty-modal"
  []
  (when (state/read ::iam-users/modal-open?)
    [:ty-modal
     {:open true
      :on {:close #(iam-users/close-user-modal!)}}
     (edit-modal-content)]))

;; ============================================================================
;; Users List Page
;; ============================================================================

(defn users-page
  "IAM Users management page with infinite scroll"
  []
  (let [users (state/read ::iam-users/items)
        loading? (state/read ::iam-users/loading?)
        loading-more? (state/read ::iam-users/loading-more?)
        error (state/read ::iam-users/error)
        has-more? (state/read ::iam-users/has-more?)]

    [:div.p-6
     {:replicant/on-mount (fn [_]
                            (when (and (empty? users) (not loading?))
                              (iam-users/init!)))}
     [:h2.ty-text++.text-2xl.font-bold.mb-4 "Users"]

     ;; Error message
     (when error
       [:div.ty-bg-danger-.rounded.p-4.mb-4
        [:p.ty-text-danger error]])

     ;; Loading initial data
     (if (and loading? (empty? users))
       [:div.flex.justify-center.py-12
        [:div.ty-text "Loading users..."]]

       ;; Users list
       [:div.space-y-3
        (for [user users]
          [:div.ty-elevated.rounded-lg.p-5.hover:ty-bg-primary-.transition-all.duration-200.cursor-pointer.border.ty-border-.hover:shadow-md
           {:key (:euuid user)
            :on {:click #(iam-users/open-user-modal! user)}}

           ;; Balanced layout: Avatar + Info on left, Status on right
           [:div.flex.items-start.justify-between.gap-6
            ;; Left side: Avatar + User Info
            [:div.flex.items-start.gap-4.flex-1.min-w-0
             ;; Avatar
             [:div.flex-shrink-0
              (if (:avatar user)
                [:img.w-12.h-12.rounded-full.object-cover
                 {:src (:avatar user)
                  :alt (:name user)}]
                (avatar/avatar-img {:name (:name user)
                                    :size "w-12 h-12"
                                    :class "object-cover"}))]

             ;; User info + tags
             [:div.flex-1.min-w-0
              ;; Username
              [:h3.ty-text.font-semibold.text-base.mb-1 (:name user)]

              ;; Full name
              (when-let [person-info (first (:person_info user))]
                [:div.ty-text-.text-sm.mb-1.5
                 (str (:given_name person-info) " " (:family_name person-info))])

              ;; Email
              (when-let [person-info (first (:person_info user))]
                (when-let [email (:email person-info)]
                  [:div.ty-text-.text-xs.flex.items-center.gap-1.mb-3
                   [:ty-icon {:name "mail"
                              :size "sm"}]
                   email]))

              ;; Tags section with better spacing
              (when (or (seq (:roles user)) (seq (:groups user)))
                [:div.flex.flex-wrap.gap-1.5.pt-1
                 (when-let [roles (seq (:roles user))]
                   (for [role roles]
                     (role-tag (:name role))))

                 (when-let [groups (seq (:groups user))]
                   (for [group groups]
                     (group-tag (:name group))))])]]

            ;; Right side: Status
            [:div.flex-shrink-0
             (status-badge (:active user))]]])

        ;; Load more section
        (when has-more?
          [:div.py-4.text-center
           (if loading-more?
             [:div.ty-text "Loading more users..."]
             [:button.ty-bg-primary.ty-text-primary++.px-6.py-2.rounded.hover:opacity-80.transition-opacity
              {:on {:click #(iam-users/load-more!)}}
              "Load More"])])])

     ;; Edit modal
     (edit-modal)]))
