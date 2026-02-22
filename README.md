# Rogue

🔐 **Authentication** • 🔄 **Transport** • 📊 **GraphQL** 

A clean, generic library for building authenticated GraphQL applications in ClojureScript.

## 🎯 Purpose

Rogue provides three core capabilities:
- **OIDC/JWT Authentication** - Handle OAuth flows and token management
- **GraphQL Query Building** - Build queries/mutations using Clojure data structures  
- **HTTP Transport** - Execute GraphQL with automatic auth header injection

## 📦 Installation

Add to your `deps.edn`:

```clojure
{:deps {dev.gersak/rogue {:local/root "../rogue"}}}
```

## 🚀 Quick Start

### 1. Setup Authentication & Endpoint

```clojure
(ns my-app.core
  (:require [rogue :as rogue]))

;; Initialize OIDC
(rogue/init! {:authority "https://auth.example.com"
              :client_id "your-client-id"
              :redirect_uri "http://localhost:3000/callback"
              :response_type "code"
              :scope "openid profile email"})

;; Set GraphQL endpoint
(rogue/set-endpoint! "https://api.example.com/graphql")
```

### 2. Build GraphQL Queries

```clojure
;; Simple query
(def search-users-query
  (rogue/queries
    [{:query :searchUser
      :args {:limit 10}
      :selection {:id nil
                  :name nil
                  :email nil}}]))

;; Query with nested selections
(def user-with-relations-query
  (rogue/queries
    [{:query :getUser
      :args {:id "user-123"}
      :selection {:id nil
                  :name nil
                  :email nil
                  :groups [{:selections {:id nil
                                         :name nil}}]
                  :roles [{:selections {:name nil
                                        :permissions nil}}]}}]))
```

### 3. Build Mutations

```clojure
;; Mutation with variables
(def create-user-mutation
  (rogue/mutations
    [{:mutation :createUser
      :variables {:user {:name "Jane Doe"
                         :email "jane@example.com"}}
      :types {:user :UserInput}
      :selection {:id nil
                  :name nil
                  :email nil}}]))
;; Returns: {:query "mutation($var__123:UserInput){...}"
;;           :variables {...}}
```

### 4. Execute Queries & Mutations

```clojure
(require '[cljs.core.async :refer [go <!]])

;; Get current user token
(def token (rogue/extract-access (rogue/get-user)))

;; Execute query
(go
  (let [result (<! (rogue/query! {:query search-users-query
                                  :token token}))]
    (when (:ok result)
      (println "Users:" (get-in result [:data :data])))))

;; Execute mutation  
(go
  (let [{:keys [query variables]} create-user-mutation
        result (<! (rogue/mutate! {:query query
                                   :variables variables
                                   :token token}))]
    (if (:ok result)
      (println "User created:" (get-in result [:data :data]))
      (println "Error:" (:error result)))))
```

## 📚 API Reference

### Authentication

```clojure
;; Initialize OIDC client
(rogue/init! config)

;; Trigger sign-in redirect
(rogue/sign-in-redirect!)

;; Silent token renewal
(rogue/sign-in-silent!)

;; Sign out
(rogue/sign-out-redirect!)

;; Get current user
(rogue/get-user) ;=> user-object or nil

;; Handle OAuth callback
(rogue/handle-callback!)

;; JWT utilities
(rogue/decode-token token)
(rogue/extract-access user)
(rogue/process-user-token user)
```

### GraphQL Query Building

```clojure
;; Build queries
(rogue/queries [{:query :queryName
                 :alias "customName"  ; optional
                 :args {:param "value"}  ; optional
                 :selection {...}}])

;; Build mutations (returns {:query ... :variables ...})
(rogue/mutations [{:mutation :mutationName
                   :alias :customName  ; optional
                   :variables {:var {...}}
                   :types {:var :InputType}
                   :args {:static "value"}  ; optional
                   :selection {...}}])

;; Convert any Clojure data to GraphQL
(rogue/->graphql {:name "John" :age 30})
;=> "{name: \"John\" age: 30}"
```

### Transport

```clojure
;; Set GraphQL endpoint
(rogue/set-endpoint! "https://api.example.com/graphql")

;; Execute query (returns core.async channel)
(rogue/query! {:query "..." :token "..." :variables {...}})

;; Execute mutation (returns core.async channel)
(rogue/mutate! {:query "..." :variables {...} :token "..."})

;; Execute with helper (returns core.async channel)
(rogue/execute-query query-string {:token "..."})

;; Extract data from response
(rogue/extract-data response)
;=> {:ok true :data {...}} or {:ok false :errors [...]}
```

## 🎨 GraphQL Selection Syntax

### Simple Fields

```clojure
{:id nil       ; Simple field (no nesting)
 :name nil
 :email nil}
```

### Nested Selections

```clojure
{:groups [{:selections {:id nil
                        :name nil}}]}
```

### Nested with Arguments

```clojure
{:groups [{:args {:type "admin"}
           :selections {:id nil
                        :name nil}}]}
```

### Nested with Alias

```clojure
{:groups [{:alias :admin_groups
           :selections {:id nil
                        :name nil}}]}
```

## 💡 Type Conversions

Rogue automatically converts Clojure types to GraphQL:

```clojure
"hello"                    => "hello"
42                         => 42
true                       => true
:user-name                 => user_name  (kebab to snake)
[1 2 3]                    => [1 2 3]
{:name "John" :age 30}     => {name: "John" age: 30}
#uuid "..."                => "..."
#inst "2024-01-01"         => "2024-01-01T00:00:00Z"
nil                        => null
```

## 📋 Complete Example

```clojure
(ns my-app.data
  (:require [rogue :as rogue]
            [cljs.core.async :refer [go <!]]))

;; Initialize
(defonce initialized?
  (do
    (rogue/init! {:authority "https://auth.example.com"
                  :client_id "app-client"
                  :redirect_uri "http://localhost:3000/callback"
                  :scope "openid profile email"})
    (rogue/set-endpoint! "https://api.example.com/graphql")
    true))

;; Helper to get token
(defn get-token []
  (when-let [user (rogue/get-user)]
    (rogue/extract-access user)))

;; Fetch users with groups
(defn fetch-users []
  (go
    (let [query (rogue/queries
                  [{:query :searchUser
                    :args {:limit 20}
                    :selection {:id nil
                                :name nil
                                :email nil
                                :groups [{:selections {:name nil}}]}}])
          result (<! (rogue/query! {:query query
                                    :token (get-token)}))]
      (if (:ok result)
        (get-in result [:data :data :searchUser])
        (do
          (js/console.error "Failed to fetch users:" (:error result))
          [])))))

;; Create new user
(defn create-user! [user-data]
  (go
    (let [{:keys [query variables]} (rogue/mutations
                                      [{:mutation :createUser
                                        :variables {:user user-data}
                                        :types {:user :UserInput}
                                        :selection {:id nil
                                                    :name nil
                                                    :email nil}}])
          result (<! (rogue/mutate! {:query query
                                     :variables variables
                                     :token (get-token)}))]
      (if (:ok result)
        (get-in result [:data :data :createUser])
        (throw (ex-info "Failed to create user" {:error (:error result)}))))))
```

## 🔧 Advanced Usage

### Custom Headers

```clojure
(rogue/query! {:query "..."
               :token token
               :headers {"X-Custom-Header" "value"}})
```

### Error Handling

```clojure
(require '[rogue.transport :as transport])

(go
  (let [result (<! (rogue/query! {...}))]
    (cond
      (transport/auth-error? result)
      (do (println "Auth failed, redirecting...")
          (rogue/sign-in-redirect!))
      
      (transport/network-error? result)
      (println "Network error:" (:error result))
      
      (transport/graphql-error? result)
      (println "GraphQL errors:" (:errors result))
      
      :else
      (println "Success:" (:data result)))))
```

### Compact GraphQL (No Formatting)

```clojure
(require '[rogue.graphql :as gql])

(binding [gql/*with-indent* false]
  (rogue/queries [...]))
;=> Single-line GraphQL string
```

## 📝 License

MIT

---

**Clean. Generic. Ready to use.**
