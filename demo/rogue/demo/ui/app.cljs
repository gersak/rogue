(ns rogue.demo.ui.app
  "Main authenticated application shell"
  (:require [rogue.demo.app :as state]
            [rogue.demo.auth :as auth]
            [rogue.demo.ui.user-settings :as settings]))

;; ============================================================================
;; Event Handlers
;; ============================================================================

(defn on-logout-click
  "Handle logout button click"
  []
  (auth/signout!))

(defn on-settings-click
  "Open settings modal"
  []
  (settings/on-open-settings))

;; ============================================================================
;; Components
;; ============================================================================

(defn header
  "Application header with user info and logout"
  []
  (let [user (auth/get-user)
        user-name (or (:name user) (:sub user) (:email user) "User")]
    [:header.ty-elevated.p-4.flex.items-center.justify-between.border-b.ty-border-
     [:div.flex.items-center.gap-4
      [:h1.ty-text++.text-xl.font-bold "EYWA Application"]
      [:span.ty-text-.text-sm "Connected to EYWA"]]

     [:div.flex.items-center.gap-3
      [:div.text-right
       [:div.ty-text.font-medium user-name]
       [:div.ty-text-.text-xs "Authenticated"]]

      ;; Settings button
      [:ty-button
       {:flavor "neutral"
        :size "sm"
        :on {:click on-settings-click}}
       [:ty-icon {:name "settings"
                  :size "sm"}]]

      ;; Logout button
      [:ty-button
       {:flavor "neutral"
        :size "sm"
        :on {:click on-logout-click}}
       [:ty-icon {:name "logout"
                  :size "sm"}]
       [:span.ml-2 "Logout"]]]]))

(defn content
  "Main content area"
  []
  (let [user (auth/get-user)
        access (auth/get-access)]
    [:main.ty-content.p-6.flex-1.overflow-auto
     [:div.max-w-4xl.mx-auto
      [:div.ty-elevated.rounded-lg.p-6.mb-6
       [:h2.ty-text++.text-2xl.font-bold.mb-4 "Welcome to EYWA"]
       [:p.ty-text.mb-4
        "You are now authenticated and connected to the EYWA backend."]
       [:p.ty-text-.text-sm
        "This is the main application shell. Add your application components here."]]

      ;; User Info Section
      [:div.ty-elevated.rounded-lg.p-6.mb-6
       [:h3.ty-text+.text-lg.font-semibold.mb-4 "User Information"]
       [:div.space-y-2
        [:div.flex.justify-between.py-2.border-b.ty-border--
         [:span.ty-text-.font-medium "Name:"]
         [:span.ty-text (:name user "N/A")]]
        [:div.flex.justify-between.py-2.border-b.ty-border--
         [:span.ty-text-.font-medium "Email:"]
         [:span.ty-text (:email user "N/A")]]
        [:div.flex.justify-between.py-2.border-b.ty-border--
         [:span.ty-text-.font-medium "Subject:"]
         [:span.ty-text.font-mono.text-xs (:sub user "N/A")]]]]

      ;; Access Control Info
      (when access
        [:div.ty-elevated.rounded-lg.p-6
         [:h3.ty-text+.text-lg.font-semibold.mb-4 "Access Control"]
         [:div.space-y-3
          [:div
           [:div.ty-text-.text-sm.font-medium.mb-1 "Superuser:"]
           [:div
            (if (:super access)
              [:span.ty-bg-success-.ty-text-success.px-2.py-1.rounded.text-sm "Yes"]
              [:span.ty-bg-neutral.ty-text.px-2.py-1.rounded.text-sm "No"])]]

          [:div
           [:div.ty-text-.text-sm.font-medium.mb-1 "Roles:"]
           (if (empty? (:roles access))
             [:span.ty-text-.text-sm.italic "No roles"]
             [:div.flex.flex-wrap.gap-2
              (for [role (:roles access)]
                [:span.ty-bg-primary-.ty-text-primary.px-2.py-1.rounded.text-xs.font-mono
                 {:key (str role)}
                 (str role)])])]

          [:div
           [:div.ty-text-.text-sm.font-medium.mb-1 "Permissions:"]
           (if (empty? (:permissions access))
             [:span.ty-text-.text-sm.italic "No permissions"]
             [:div.flex.flex-wrap.gap-2
              (for [perm (:permissions access)]
                [:span.ty-bg-info-.ty-text-info.px-2.py-1.rounded.text-xs
                 {:key (str perm)}
                 perm])])]]])

      ;; Next Steps
      [:div.ty-bg-warning-.border.ty-border-warning.rounded-lg.p-6
       [:div.flex.items-start.gap-3
        [:ty-icon.ty-text-warning++.mt-0.5
         {:name "info"
          :size "sm"}]
        [:div.flex-1
         [:h3.ty-text-warning++.font-semibold.mb-2 "Next Steps"]
         [:ul.ty-text-warning.text-sm.space-y-1.list-disc.list-inside
          [:li "Add your application components to this shell"]
          [:li "Use the auth state for access control"]
          [:li "Make authenticated requests to EYWA backend"]
          [:li "Implement your application features"]]]]]]]))

(defn footer
  "Application footer"
  []
  [:footer.ty-elevated.p-4.border-t.ty-border-.text-center
   [:p.ty-text-.text-sm
    "EYWA Application • "
    [:a.ty-text-primary.underline
     {:href "https://github.com/gersak/rogue"
      :target "_blank"}
     "Documentation"]]])

(defn main-app
  []
  [:div.ty-canvas.w-full.h-full.flex.flex-col
   (header)
   (content)
   (footer)
   ;; Settings modal
   (settings/settings-modal)])
