(ns gersak.rogue.ui.login
  "Login page with connection selector"
  (:require [gersak.rogue.state :as state]
            [gersak.rogue.auth.oidc :as oidc]
            [gersak.rogue.auth.storage :as storage]
            [gersak.rogue.utils.replicant :as r-utils]))

;; ============================================================================
;; Event Handlers
;; ============================================================================

(defn on-connection-select [event]
  "Handle connection selection from dropdown"
  (let [{:keys [value]} (r-utils/handle-ty-dropdown event)
        connections (storage/select-connection! value)]
    (reset! state/connections connections)))

(defn on-login-click []
  "Handle login button click"
  (when-let [conn (storage/get-selected-connection)]
    (oidc/create-user-manager! (:url conn))
    (oidc/setup-events!)
    (oidc/signin-redirect!)))

(defn on-add-connection [event]
  "Handle adding a new connection"
  (.preventDefault event)
  (let [form (.-target event)
        name-input (.querySelector form "input[name=name]")
        url-input (.querySelector form "input[name=url]")
        name (.-value name-input)
        url (.-value url-input)]
    (when (and (seq name) (seq url))
      (let [connections (storage/add-connection! name url)]
        (reset! state/connections connections)
        (swap! state/ui-state assoc :show-add-connection false)
        ;; Clear form
        (set! (.-value name-input) "")
        (set! (.-value url-input) "")))))

(defn on-remove-connection [id]
  "Handle removing a connection"
  (fn []
    (let [connections (storage/remove-connection! id)]
      (reset! state/connections connections))))

(defn toggle-add-form []
  "Toggle the add connection form"
  (swap! state/ui-state update :show-add-connection not))

;; ============================================================================
;; Components
;; ============================================================================

(defn connection-selector []
  "Connection dropdown selector"
  (let [connections @state/connections
        selected (storage/get-selected-connection)]
    [:div.mb-6
     [:ty-dropdown
      {:label "Select EYWA Backend"
       :placeholder "Choose a backend..."
       :value (:id selected)
       :on-ty-dropdown-change on-connection-select}
      (for [conn connections]
        [:ty-dropdown-option
         {:key (:id conn)
          :value (:id conn)}
         (:name conn)])]]))

(defn connection-list []
  "List of saved connections with remove buttons"
  (let [connections @state/connections
        selected-id (:id (storage/get-selected-connection))]
    [:div.mt-4.space-y-2
     [:h3.ty-text+.text-sm.font-semibold.mb-2 "Saved Connections"]
     (if (empty? connections)
       [:p.ty-text-.text-sm.italic "No connections saved yet"]
       [:div.space-y-2
        (for [conn connections]
          [:div.flex.items-center.justify-between.p-2.rounded.ty-bg-neutral.border.ty-border-
           {:key (:id conn)
            :class (when (= (:id conn) selected-id) "ty-border-primary")}
           [:div
            [:div.ty-text.font-medium (:name conn)]
            [:div.ty-text-.text-xs (:url conn)]]
           [:button.ty-text-danger.p-1.hover:ty-bg-danger-.rounded
            {:on-click (on-remove-connection (:id conn))
             :type "button"}
            [:ty-icon {:name "trash" :size "sm"}]]])])]))

(defn add-connection-form []
  "Form to add a new connection"
  (let [show? (:show-add-connection @state/ui-state)]
    (when show?
      [:div.mt-4.p-4.ty-elevated.rounded-lg.border.ty-border-
       [:h3.ty-text+.font-semibold.mb-4 "Add New Connection"]
       [:form.space-y-4
        {:on-submit on-add-connection}
        [:div
         [:ty-input
          {:type "text"
           :name "name"
           :label "Connection Name"
           :placeholder "My EYWA Server"
           :required true}]]
        [:div
         [:ty-input
          {:type "url"
           :name "url"
           :label "Server URL"
           :placeholder "https://eywa.example.com"
           :required true}]]
        [:div.flex.gap-2
         [:ty-button
          {:type "submit"
           :flavor "primary"}
          [:ty-icon {:name "plus" :size "sm"}]
          [:span.ml-2 "Add Connection"]]
         [:ty-button
          {:type "button"
           :flavor "neutral"
           :on-click toggle-add-form}
          "Cancel"]]]])))

(defn login-button []
  "Main login button"
  (let [selected (storage/get-selected-connection)
        loading? (:loading @state/auth-state)]
    [:ty-button
     {:flavor "primary"
      :size "lg"
      :disabled (or (nil? selected) loading?)
      :class "w-full"
      :on-click on-login-click}
     [:ty-icon {:name "login" :size "sm"}]
     [:span.ml-2
      (cond
        loading? "Redirecting..."
        selected (str "Login to " (:name selected))
        :else "Select a backend")]]))

(defn error-message []
  "Display error message if present"
  (when-let [error (:error @state/auth-state)]
    [:div.ty-bg-danger-.ty-border-danger.border.rounded-lg.p-4.mb-4.flex.items-start.gap-3
     [:ty-icon {:name "alert-circle" :size "sm" :class "ty-text-danger++ mt-0.5"}]
     [:div.flex-1
      [:h4.ty-text-danger++.font-semibold "Authentication Error"]
      [:p.ty-text-danger.text-sm.mt-1 error]]]))

(defn login-page []
  "Main login page component"
  [:div.ty-canvas.w-full.h-full.flex.items-center.justify-center.p-4
   [:div.ty-elevated.rounded-lg.shadow-lg.max-w-md.w-full.p-8
    [:div.text-center.mb-8
     [:h1.ty-text++.text-3xl.font-bold.mb-2 "EYWA Login"]
     [:p.ty-text-.text-sm "Connect to your EYWA backend"]]

    [error-message]
    [connection-selector]
    [login-button]

    [:div.mt-6.pt-6.border-t.ty-border-
     [:div.flex.justify-between.items-center.mb-4
      [:h3.ty-text+.font-semibold "Connections"]
      (when-not (:show-add-connection @state/ui-state)
        [:ty-button
         {:flavor "neutral"
          :size "sm"
          :on-click toggle-add-form}
         [:ty-icon {:name "plus" :size "sm"}]
         [:span.ml-2 "Add"]])]
     [connection-list]
     [add-connection-form]]]])

;; ============================================================================
;; Loading Screen
;; ============================================================================

(defn loading-screen []
  "Loading screen shown during authentication"
  [:div.ty-canvas.w-full.h-full.flex.items-center.justify-center
   [:div.text-center
    [:div.animate-spin.mb-4.flex.justify-center
     [:ty-icon {:name "loader" :size "lg" :class "ty-text-primary"}]]
    [:p.ty-text+.text-lg "Authenticating..."]
    [:p.ty-text-.text-sm.mt-2 "Please wait while we sign you in"]]])
