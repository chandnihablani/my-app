
package com.example.quickchat

import android.os.Bundle
import android.util.Patterns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ChatUser(
    val uid: String = "",
    val name: String = "",
    val email: String = ""
)

data class ChatMessage(
    val senderId: String = "",
    val text: String = "",
    val timestamp: Long = 0L
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    QuickChatApp()
                }
            }
        }
    }
}

@Composable
fun QuickChatApp() {
    val auth = remember { FirebaseAuth.getInstance() }

    var currentScreen by remember {
        mutableStateOf(
            if (auth.currentUser != null) "conversations" else "login"
        )
    }

    var selectedUser by remember {
        mutableStateOf<ChatUser?>(null)
    }

    when (currentScreen) {

        "login" -> LoginScreen(
            onLoginSuccess = {
                currentScreen = "conversations"
            },
            onNavigateToRegister = {
                currentScreen = "register"
            }
        )

        "register" -> RegisterScreen(
            onRegisterSuccess = {
                currentScreen = "conversations"
            },
            onNavigateToLogin = {
                currentScreen = "login"
            }
        )

        "conversations" -> ConversationsScreen(
            onUserClick = { user ->
                selectedUser = user
                currentScreen = "chat"
            },
            onLogout = {
                auth.signOut()
                selectedUser = null
                currentScreen = "login"
            }
        )

        "chat" -> {
            selectedUser?.let { receiver ->
                ChatScreen(
                    receiver = receiver,
                    onBack = {
                        currentScreen = "conversations"
                    }
                )
            }
        }
    }
}

// LOGIN SCREEN

@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    onNavigateToRegister: () -> Unit
) {
    val context = LocalContext.current
    val auth = remember { FirebaseAuth.getInstance() }

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "Welcome Back",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(32.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email
            ),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                val cleanEmail = email.trim()

                when {
                    cleanEmail.isEmpty() || password.isEmpty() -> {
                        Toast.makeText(
                            context,
                            "Please fill all fields",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches() -> {
                        Toast.makeText(
                            context,
                            "Enter a valid email",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    else -> {
                        isLoading = true

                        auth.signInWithEmailAndPassword(
                            cleanEmail,
                            password
                        ).addOnSuccessListener {
                            isLoading = false
                            onLoginSuccess()
                        }.addOnFailureListener {
                            isLoading = false
                            Toast.makeText(
                                context,
                                it.message ?: "Login failed",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            },
            enabled = !isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text(if (isLoading) "LOGGING IN..." else "LOGIN")
        }

        Spacer(modifier = Modifier.height(16.dp))

        TextButton(onClick = onNavigateToRegister) {
            Text("Don't have an account? Register")
        }
    }
}

// REGISTER SCREEN

@Composable
fun RegisterScreen(
    onRegisterSuccess: () -> Unit,
    onNavigateToLogin: () -> Unit
) {
    val context = LocalContext.current
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }

    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "Create Account",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(24.dp))

        OutlinedTextField(
            value = fullName,
            onValueChange = { fullName = it },
            label = { Text("Full Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email
            ),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it },
            label = { Text("Confirm Password") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                val cleanName = fullName.trim()
                val cleanEmail = email.trim()

                when {
                    cleanName.isEmpty() ||
                            cleanEmail.isEmpty() ||
                            password.isEmpty() ||
                            confirmPassword.isEmpty() -> {
                        Toast.makeText(
                            context,
                            "All fields are required",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches() -> {
                        Toast.makeText(
                            context,
                            "Invalid email format",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    password.length < 6 -> {
                        Toast.makeText(
                            context,
                            "Password must be at least 6 characters",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    password != confirmPassword -> {
                        Toast.makeText(
                            context,
                            "Passwords do not match",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    else -> {
                        isLoading = true

                        auth.createUserWithEmailAndPassword(
                            cleanEmail,
                            password
                        ).addOnSuccessListener { result ->

                            val uid = result.user?.uid

                            if (uid == null) {
                                isLoading = false
                                Toast.makeText(
                                    context,
                                    "User ID not found",
                                    Toast.LENGTH_SHORT
                                ).show()
                                return@addOnSuccessListener
                            }

                            val userData = hashMapOf(
                                "uid" to uid,
                                "name" to cleanName,
                                "email" to cleanEmail
                            )

                            db.collection("users")
                                .document(uid)
                                .set(userData)
                                .addOnSuccessListener {
                                    isLoading = false
                                    onRegisterSuccess()
                                }
                                .addOnFailureListener { error ->
                                    isLoading = false
                                    Toast.makeText(
                                        context,
                                        error.message ?: "Could not save user",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }

                        }.addOnFailureListener { error ->
                            isLoading = false
                            Toast.makeText(
                                context,
                                error.message ?: "Registration failed",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            },
            enabled = !isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text(if (isLoading) "CREATING..." else "REGISTER")
        }

        Spacer(modifier = Modifier.height(16.dp))

        TextButton(onClick = onNavigateToLogin) {
            Text("Already have an account? Login")
        }
    }
}

// CONVERSATIONS SCREEN

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationsScreen(
    onUserClick: (ChatUser) -> Unit,
    onLogout: () -> Unit
) {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }
    val context = LocalContext.current

    val currentUid = auth.currentUser?.uid ?: ""

    var usersList by remember {
        mutableStateOf<List<ChatUser>>(emptyList())
    }

    var lastMessages by remember {
        mutableStateOf<Map<String, String>>(emptyMap())
    }

    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf("") }

    // Listen to all registered users

    DisposableEffect(currentUid) {
        val listener = db.collection("users")
            .addSnapshotListener { snapshot, error ->

                if (error != null) {
                    isLoading = false
                    loadError = error.message ?: "Could not load users"
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    usersList = snapshot.documents.mapNotNull { doc ->
                        val uid = doc.getString("uid") ?: doc.id
                        val name = doc.getString("name") ?: ""
                        val email = doc.getString("email") ?: ""

                        if (uid.isNotEmpty() && name.isNotEmpty()) {
                            ChatUser(uid, name, email)
                        } else {
                            null
                        }
                    }.filter { it.uid != currentUid }

                    isLoading = false
                    loadError = ""
                }
            }

        onDispose {
            listener.remove()
        }
    }

    // Listen to each user's latest message

    DisposableEffect(usersList, currentUid) {
        val listeners = mutableListOf<ListenerRegistration>()

        usersList.forEach { user ->
            val chatId = getChatRoomId(currentUid, user.uid)

            val listener = db.collection("chats")
                .document(chatId)
                .addSnapshotListener { document, error ->

                    if (error == null) {
                        val lastMessage = document?.getString("lastMessage")
                            ?: "Tap to start chatting"

                        lastMessages = lastMessages +
                                (user.uid to lastMessage)
                    }
                }

            listeners.add(listener)
        }

        onDispose {
            listeners.forEach { it.remove() }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Chats",
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    TextButton(onClick = onLogout) {
                        Text(
                            "Logout",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            )
        }
    ) { paddingValues ->

        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            loadError.isNotEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Error: $loadError")
                }
            }

            usersList.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No other users registered yet.",
                        color = Color.Gray
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                ) {
                    items(
                        items = usersList,
                        key = { it.uid }
                    ) { user ->

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUserClick(user)
                                }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        MaterialTheme.colorScheme.primaryContainer
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    user.name.firstOrNull()
                                        ?.uppercase() ?: "?",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    user.name,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                Text(
                                    lastMessages[user.uid]
                                        ?: "Tap to start chatting",
                                    color = Color.Gray,
                                    fontSize = 14.sp,
                                    maxLines = 1
                                )
                            }
                        }

                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

// CHAT SCREEN

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    receiver: ChatUser,
    onBack: () -> Unit
) {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }
    val context = LocalContext.current

    val currentUid = auth.currentUser?.uid ?: ""

    val chatId = remember(currentUid, receiver.uid) {
        getChatRoomId(currentUid, receiver.uid)
    }

    var messageText by remember { mutableStateOf("") }
    var messages by remember {
        mutableStateOf<List<ChatMessage>>(emptyList())
    }

    var isSending by remember { mutableStateOf(false) }

    // Real-time message listener

    DisposableEffect(chatId) {
        val listener = db.collection("chats")
            .document(chatId)
            .collection("messages")
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->

                if (error != null) {
                    Toast.makeText(
                        context,
                        error.message ?: "Could not load messages",
                        Toast.LENGTH_LONG
                    ).show()
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    messages = snapshot.documents.mapNotNull { doc ->
                        val senderId = doc.getString("senderId") ?: ""
                        val text = doc.getString("text") ?: ""
                        val timestamp = doc.getLong("timestamp") ?: 0L

                        if (senderId.isNotEmpty() && text.isNotEmpty()) {
                            ChatMessage(senderId, text, timestamp)
                        } else {
                            null
                        }
                    }
                }
            }

        onDispose {
            listener.remove()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        receiver.name,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text("←", fontSize = 25.sp)
                    }
                }
            )
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = messageText,
                    onValueChange = { messageText = it },
                    placeholder = {
                        Text("Type a message...")
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(24.dp),
                    maxLines = 4
                )

                Spacer(modifier = Modifier.width(8.dp))

                IconButton(
                    enabled = !isSending,
                    onClick = {
                        val cleanMessage = messageText.trim()

                        if (cleanMessage.isNotEmpty()) {
                            val currentTime = System.currentTimeMillis()

                            val chatRef = db.collection("chats")
                                .document(chatId)

                            val messageRef = chatRef
                                .collection("messages")
                                .document()

                            val messageData = hashMapOf(
                                "senderId" to currentUid,
                                "text" to cleanMessage,
                                "timestamp" to currentTime
                            )

                            val chatData = hashMapOf(
                                "lastMessage" to cleanMessage,
                                "timestamp" to currentTime,
                                "participants" to listOf(
                                    currentUid,
                                    receiver.uid
                                )
                            )

                            isSending = true

                            // Save message and update chat together

                            db.runBatch { batch ->
                                batch.set(messageRef, messageData)
                                batch.set(
                                    chatRef,
                                    chatData,
                                    SetOptions.merge()
                                )
                            }.addOnSuccessListener {
                                isSending = false
                                messageText = ""
                            }.addOnFailureListener { error ->
                                isSending = false

                                Toast.makeText(
                                    context,
                                    error.message ?: "Message failed",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                ) {
                    Text(
                        "➤",
                        fontSize = 23.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    ) { paddingValues ->

        if (messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Start your conversation!",
                    color = Color.Gray
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages) { message ->

                    val isSentByMe = message.senderId == currentUid

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isSentByMe) {
                            Arrangement.End
                        } else {
                            Arrangement.Start
                        }
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 260.dp)
                                .clip(
                                    RoundedCornerShape(
                                        topStart = 16.dp,
                                        topEnd = 16.dp,
                                        bottomStart = if (isSentByMe) 16.dp else 4.dp,
                                        bottomEnd = if (isSentByMe) 4.dp else 16.dp
                                    )
                                )
                                .background(
                                    if (isSentByMe) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    }
                                )
                                .padding(
                                    horizontal = 14.dp,
                                    vertical = 10.dp
                                )
                        ) {
                            Text(
                                text = message.text,
                                color = if (isSentByMe) {
                                    Color.White
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontSize = 15.sp
                            )

                            if (message.timestamp > 0L) {
                                Spacer(modifier = Modifier.height(4.dp))

                                Text(
                                    text = SimpleDateFormat(
                                        "hh:mm a",
                                        Locale.getDefault()
                                    ).format(Date(message.timestamp)),
                                    fontSize = 10.sp,
                                    color = if (isSentByMe) {
                                        Color.White.copy(alpha = 0.75f)
                                    } else {
                                        Color.Gray
                                    },
                                    modifier = Modifier.align(Alignment.End)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// COMMON CHAT ROOM ID

fun getChatRoomId(
    uid1: String,
    uid2: String
): String {
    return if (uid1 < uid2) {
        "${uid1}_${uid2}"
    } else {
        "${uid2}_${uid1}"
    }
}
