extends CharacterBody3D
@export var valid = true


func setColor(color : Color):
	self.color = color
	var material1 : Material = $cambod/soul.get_surface_override_material(0)
	material1.albedo_color = color
	material1.emission = color
	var material2 : Material = $cambod/soul.get_surface_override_material(1)
	material2.albedo_color = color
	material2.emission = color
