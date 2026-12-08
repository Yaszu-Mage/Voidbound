extends CharacterBody3D

@onready var checker : MeshInstance3D = $checker
const SPEED = 5.0
const JUMP_VELOCITY = 4.5
var rot : Vector2 = Vector2.ZERO
var soundHandler = preload("res://scenes/blip.tscn")
var lastPosition = self.global_position
var tickHead = 100
var tick = 0
var distanceForStep = 4
var color : Color = Color.RED
@onready var world = self.get_parent()


@onready var camera = $cambod/Camera3D
func _ready() -> void:
	self.global_position = Vector3(randi_range(0,16),self.global_position.y,randi_range(0,16))
	jumpButton.pressed.connect(jump)
	

func jump():
	if is_on_floor():
		velocity.y = JUMP_VELOCITY

func setColor(color : Color):
	print("ran")
	self.color = color
	var material1 : Material = $cambod/soul.get_surface_override_material(0)
	material1.albedo_color = color
	material1.emission = color
	var material2 : Material = $cambod/soul.get_surface_override_material(1)
	material2.albedo_color = color
	material2.emission = color

var isMobile = OS.get_name() == "mobile" or OS.get_name() == "android"
@onready var joystick : VirtualJoystick = world.joystick
@onready var jumpButton : BaseButton = $"../../../../Mobile Controls/Buttons/Jump"
func _physics_process(delta: float) -> void:
	# Add the gravity.
	checker.global_position.y = 0
	var direction = Vector2.ZERO
	if isMobile:
		var joyStickdir := Input.get_vector("ui_left","ui_right","ui_up","ui_down")
		direction += joyStickdir
		direction = Vector2(clamp(direction.x,-1,1),clamp(direction.y,-1,1))
	if not is_on_floor():
			velocity += get_gravity() * delta
	if (Input.is_action_just_pressed("escape")):
			if (Input.mouse_mode == Input.MOUSE_MODE_CAPTURED):
				Input.mouse_mode = Input.MOUSE_MODE_VISIBLE
			else:
				Input.mouse_mode = Input.MOUSE_MODE_CAPTURED
	move_and_slide()
	if Input.mouse_mode != Input.MOUSE_MODE_CAPTURED:
		return
	else:
		# Handle jump.
		if Input.is_action_just_pressed("ui_accept") and is_on_floor():
			velocity.y = JUMP_VELOCITY
		# Get the input direction and handle the movement/deceleration.
		# As good practice, you should replace UI actions with custom gameplay actions.
		var input_dir := Input.get_vector("left", "right", "forward", "back")
		direction = ($cambod.transform.basis * Vector3(input_dir.x, 0, input_dir.y)).normalized()
	if direction:
			velocity.x = direction.x * SPEED
			velocity.z = direction.z * SPEED
	else:
			velocity.x = move_toward(velocity.x, 0, SPEED)
			velocity.z = move_toward(velocity.z, 0, SPEED)
	move_and_slide()
	if tick >= 20 && self.global_position.distance_to(lastPosition) >= distanceForStep && is_on_floor():
		var instance = soundHandler.instantiate()
		instance.audio = "Step"
		add_child(instance)
		tick = 0
		lastPosition = self.global_position
	tick += 1

const sense = 0.001
const lowestRot = 70
const highestRot = 70

func _unhandled_input(event: InputEvent) -> void:
	if event is InputEventMouseMotion and Input.mouse_mode == Input.MOUSE_MODE_CAPTURED:
		$cambod.rotate_y(-event.relative.x * sense)
		camera.rotate_x(-event.relative.y * sense)
		camera.rotation.x = clampf(camera.rotation.x, -deg_to_rad(lowestRot), deg_to_rad(highestRot))
		rot = Vector2(camera.rotation.x,$cambod.rotation.y)
	if event is InputEventGesture:
		pass
