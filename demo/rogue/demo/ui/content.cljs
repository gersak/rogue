(ns rogue.demo.ui.content
  "Content components for different routes"
  (:require [rogue.demo.state :as state]
            [rogue.demo.ui.iam.users :as iam-users-ui]))

;; ============================================================================
;; Helper Components
;; ============================================================================

(defn page-container
  "Standard page container"
  [title description & content]
  [:div.p-6
   [:h2.ty-text++.text-2xl.font-bold.mb-2 title]
   [:p.ty-text-.mb-6 description]
   (into [:div] content)])

;; ============================================================================
;; Welcome / Landing Page
;; ============================================================================

(defn welcome-page
  "Default landing page after login"
  []
  (let [user (state/read :rogue.demo.state.auth/user)
        user-name (or (:name user) (:sub user) (:email user) "User")]
    (page-container
     "Welcome to EYWA"
     "Navigate using the sidebar to access different modules."
     [:div.space-y-4
      [:div.ty-bg-primary-.rounded.p-4
       [:h3.ty-text-primary.font-semibold.mb-2 "Getting Started"]
       [:p.ty-text.text-sm
        "Use the navigation sidebar on the left to explore different modules:"]]
      [:div.grid.grid-cols-1.md:grid-cols-3.gap-4
       [:div.ty-elevated.p-4.rounded
        [:h4.ty-text+.font-semibold.mb-2 "Datasets"]
        [:p.ty-text-.text-sm "Manage and explore your datasets"]]
       [:div.ty-elevated.p-4.rounded
        [:h4.ty-text+.font-semibold.mb-2 "IAM"]
        [:p.ty-text-.text-sm "Identity and access management"]]
       [:div.ty-elevated.p-4.rounded
        [:h4.ty-text+.font-semibold.mb-2 "Robotics"]
        [:p.ty-text-.text-sm "Robot management and control"]]]])))

;; ============================================================================
;; Datasets Module
;; ============================================================================

(defn datasets-landing
  "Datasets module landing page"
  []
  (page-container
   "Datasets"
   "Manage and explore your datasets"
   [:div.ty-bg-info-.rounded.p-4
    [:p.ty-text "Select a section from the sidebar to view details."]]))

(defn datasets-modeling
  []
  (page-container
   "Datasets - Modeling"
   "Data modeling and schema management"
   [:div.space-y-3
    [:p.ty-text "This is the Modeling section."]
    [:p.ty-text-.text-sm "Content will be added here."]]))

(defn datasets-graphql
  []
  (page-container
   "Datasets - GraphQL"
   "GraphQL API and query management"
   [:div.space-y-3
    [:p.ty-text "This is the GraphQL section."]
    [:p.ty-text-.text-sm "Content will be added here."]]))

;; ============================================================================
;; IAM Module
;; ============================================================================

(defn iam-landing
  "IAM module landing page"
  []
  (page-container
   "IAM (Identity & Access Management)"
   "Manage users, roles, and permissions"
   [:div.ty-bg-info-.rounded.p-4
    [:p.ty-text "Select a section from the sidebar to view details."]]))

(defn iam-users
  "IAM Users management page - delegates to iam.users namespace"
  []
  (iam-users-ui/users-page))

(defn iam-groups
  []
  (page-container
   "IAM - Groups"
   "User groups and organization"
   [:div.space-y-3
    [:p.ty-text "This is the Groups section."]
    [:p.ty-text-.text-sm "Content will be added here."]]))

(defn iam-roles
  []
  (page-container
   "IAM - Roles"
   "Role definitions and assignments"
   [:div.space-y-3
    [:p.ty-text "This is the Roles section."]
    [:p.ty-text-.text-sm "Content will be added here."]]))

(defn iam-apps
  []
  (page-container
   "IAM - Apps"
   "Application management and integrations"
   [:div.space-y-3
    [:p.ty-text "This is the Apps section."]
    [:p.ty-text-.text-sm "Content will be added here."]]))

(defn iam-apis
  []
  (page-container
   "IAM - APIs"
   "API keys and access management"
   [:div.space-y-3
    [:p.ty-text "This is the APIs section."]
    [:p.ty-text-.text-sm "Content will be added here."]]))

;; ============================================================================
;; Robotics Module
;; ============================================================================

(defn robotics-landing
  "Robotics module landing page"
  []
  (page-container
   "Robotics"
   "Robot management and control systems"
   [:div.ty-bg-info-.rounded.p-4
    [:p.ty-text "Select a section from the sidebar to view details."]]))

(defn robotics-locations
  []
  (page-container
   "Robotics - Locations"
   "Physical locations and maps"
   [:div.space-y-3
    [:p.ty-text "This is the Locations section."]
    [:p.ty-text-.text-sm "Content will be added here."]]))

(defn robotics-git
  []
  (page-container
   "Robotics - GIT"
   "Version control and deployments"
   [:div.space-y-3
    [:p.ty-text "This is the GIT section."]
    [:p.ty-text-.text-sm "Content will be added here."]]))

(defn robotics-pools
  []
  (page-container
   "Robotics - Pools"
   "Robot pools and resource allocation"
   [:div.space-y-3
    [:p.ty-text "This is the Pools section."]
    [:p.ty-text-.text-sm "Content will be added here."]]))

(defn robotics-robots
  []
  (page-container
   "Robotics - Robots"
   "Individual robot management"
   [:div.space-y-3
    [:p.ty-text "This is the Robots section."]
    [:p.ty-text-.text-sm "Content will be added here."]]))

(defn robotics-reports
  []
  (page-container
   "Robotics - Reports"
   "Analytics and reporting"
   [:div.space-y-3
    [:p.ty-text "This is the Reports section."]
    [:p.ty-text-.text-sm "Content will be added here."]]))
