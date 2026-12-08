extends CharacterBody3D
var soundHandler = preload("res://scenes/blip.tscn")
var lastPosition = self.global_position
var tickHead = 100
var tick = 0
var distanceForStep = 1
var color : Color = Color.RED
func _process(delta: float) -> void:
	if tick >= 20 && self.global_position.distance_to(lastPosition) >= distanceForStep && is_on_floor():
		var instance = soundHandler.instantiate()
		instance.audio = "Step"
		add_child(instance)
		tick = 0 
		lastPosition = self.global_position
	tick += 1




func setColor(color : Color):
	self.color = color
	var material1 : Material = $cambod/soul.get_surface_override_material(0)
	material1.albedo_color = color
	material1.emission = color
	var material2 : Material = $cambod/soul.get_surface_override_material(1)
	material2.albedo_color = color
	material2.emission = color
